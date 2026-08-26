package com.medical.assistant.store.history;

import com.medical.assistant.bo.chat.CaseSearchCaseResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CaseSearchStore {

    private static final Logger log = LoggerFactory.getLogger(CaseSearchStore.class);

    private static final int VECTOR_LIMIT = 10;
    private static final double VECTOR_THRESHOLD = 0.6d;
    private static final String DATE_AND_VECTOR_MATCH = "date_and_vector_search_matched";
    private static final String VECTOR_MATCH = "vector_search_matched";

    @Autowired
    private VectorStore medicalCaseElasticsearchVectorStore;

    public List<CaseSearchCaseResult> search(String userId,
                                             Long subjectId,
                                             LocalDate date,
                                             String symptomText) {
        if (!hasText(userId) || subjectId == null || !hasText(symptomText)) {
            return List.of();
        }
        try {
            SearchRequest request = SearchRequest.builder()
                    // 查询的症状
                    .query(symptomText)
                    .topK(VECTOR_LIMIT)
                    .similarityThreshold(VECTOR_THRESHOLD)
                    // 引用于过滤元数据的表达式
                    // TODO .filterExpression(caseSnapshotFilter(userId, subjectId, date))
                    .build();
            // TODO medicalCaseElasticsearchVectorStore.similaritySearch(request);
            List<Document> documents = null;
            if (documents == null || documents.isEmpty()) {
                return List.of();
            }
            return toResults(documents, date == null ? VECTOR_MATCH : DATE_AND_VECTOR_MATCH);
        } catch (Exception ex) {
            log.warn("medical_case vector search failed. userId={}, subjectId={}", userId, subjectId, ex);
            return List.of();
        }
    }

    public void upsert(ConsultationCaseDocument document) {
        try {
            // 病例知识库是聊天检索读模型，只保存 FINALIZE 时刻的完整病例快照；
            // 文档 id 使用 consultation_case.id，重复写入同一个病例时由向量库覆盖同一份快照。
            medicalCaseElasticsearchVectorStore.add(List.of(Document.builder()
                    .id(document.caseId())
                    .text(document.text())
                    // 添加元数据
                    .metadata(metadata(document))
                    .build()));
        } catch (Exception ex) {
            log.warn("medical_case vector upsert failed. caseId={}", document.caseId(), ex);
        }
    }

    private List<CaseSearchCaseResult> toResults(List<Document> documents, String matchReason) {
        List<CaseSearchCaseResult> results = new ArrayList<>();
        for (Document document : documents) {
            CaseSearchCaseResult result = toResult(document, matchReason);
            if (result != null) {
                results.add(result);
            }
            if (results.size() >= VECTOR_LIMIT) {
                break;
            }
        }
        return results;
    }

    private CaseSearchCaseResult toResult(Document document, String matchReason) {
        if (document == null || document.getMetadata() == null) {
            return null;
        }
        Map<String, Object> metadata = document.getMetadata();
        return new CaseSearchCaseResult(
                text(metadata.get("caseId")),
                text(metadata.get("subjectId")),
                text(metadata.get("caseSummary")),
                text(metadata.get("finalAdvice")),
                text(metadata.get("adviceDepartments")),
                booleanValue(metadata.get("emergency")),
                text(metadata.get("caseSavedAt")),
                matchReason);
    }

    private Map<String, Object> metadata(ConsultationCaseDocument document) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        // userId 和 subjectId 用于索引层权限过滤，避免只依赖模型传入的 subjectId。
        metadata.put("userId", nullToEmpty(document.userId()));
        metadata.put("subjectId", document.subjectId());
        metadata.put("caseId", document.caseId());
        // caseSavedDate 使用 yyyy-MM-dd 字符串做等值过滤，避免日期范围过滤和时区转换复杂化。
        metadata.put("caseSavedDate", document.caseSavedAt() == null ? "" : document.caseSavedAt().toLocalDate().toString());
        // caseSavedAt 保留完整保存时间，返回给聊天层用于解释历史病例发生的时间。
        metadata.put("caseSavedAt", document.caseSavedAt() == null ? "" : document.caseSavedAt().toString());
        // caseSummary/finalAdvice/adviceDepartments/emergency 是聊天工具直接返回给模型的病例快照字段。
        metadata.put("caseSummary", nullToEmpty(document.caseSummary()));
        metadata.put("finalAdvice", nullToEmpty(document.finalAdvice()));
        metadata.put("adviceDepartments", join(document.adviceDepartments()));
        metadata.put("emergency", Boolean.TRUE.equals(document.emergency()));
        return metadata;
    }

    private Filter.Expression caseSnapshotFilter(String userId, Long subjectId, LocalDate date) {
        // 元数据过滤条件Builder
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        FilterExpressionBuilder.Op base = b.and(
                b.eq("userId", userId),
                b.eq("subjectId", String.valueOf(subjectId)));
        if (date == null) {
            // 如果日期时间为null则没有日期条件
            return base.build();
        }
        // 否则元数据过滤条件有日期时间
        return b.and(base, b.eq("caseSavedDate", date.toString())).build();
    }

    private Boolean booleanValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean booleanValue) {
            return booleanValue;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }

    private String join(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return String.join(", ", values);
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public record ConsultationCaseDocument(String userId,
                                           String conversationId,
                                           String subjectId,
                                           String caseId,
                                           String text,
                                           String caseSummary,
                                           LocalDateTime caseSavedAt,
                                           String finalAdvice,
                                           List<String> adviceDepartments,
                                           Boolean emergency) {
    }

}
