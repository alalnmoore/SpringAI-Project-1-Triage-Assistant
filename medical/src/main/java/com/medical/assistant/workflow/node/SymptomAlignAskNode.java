package com.medical.assistant.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.document.DocumentWithScore;
import com.alibaba.cloud.ai.model.RerankModel;
import com.alibaba.cloud.ai.model.RerankRequest;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.properties.SymptomAlignProperties;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class SymptomAlignAskNode extends AbstractSymptomAlignWorkflowNode {

    @Autowired
    private SymptomAlignProperties symptomAlignProperties;

    @Autowired
    @Qualifier("symptomElasticsearchVectorStore")
    private VectorStore symptomVectorStore;

    @Autowired
    private RerankModel rerankModel;

    @Override
    protected String nodeId() {
        return NODE_SYMPTOM_ALIGN_ASK;
    }

    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        ConsultationState state = readSessionState(overallState);
        // 从CaseContext对象中获取待归一化的症状
        // TODO  state.currentCaseContext().getNormalizationPendingSpans();
        List<ConsultationState.SymptomAlignmentSpan> pending = null;

        // 当所有的症状都被归一化之后
        if (pending.isEmpty()) {
            // 更新数据库中的归一化症状集合
            // TODO consultationCaseStore.updateNormalizationResult(state, state.currentCaseContextOrNull(), nodeId());
            // 归一化阶段结束，进入下一个阶段
            return output(state, OUTCOME_CONTINUE, null, Map.of());
        }

        // 接下来就要针对每一个症状实现归一化了，取一个待归一化的症状
        ConsultationState.SymptomAlignmentSpan current = pending.get(0);
        // 查询症状知识库，如果近似归一化症状数 >6 还会reRank重排
        // TODO retrieveSymptomCandidates(firstNonBlank(current.getQuerySymptom(), current.getRawSymptom()));
        List<String> candidates = null;
        if (candidates.isEmpty()) {
            String message = "症状无法安全归一化，本次分诊失败。请线下就医或咨询导诊台。";
            return cancelActiveCaseWithMessage(state, message, Map.of());
        }

        // 设置从症状知识库重查出来的语义相似的归一化症状
        current.setCandidateSymptoms(candidates);
        // 根据症状和候选构造问题
        // TODO buildSelectionQuestion(current, 0, pending.size());
        String question = null;
        // 触发中断
        return outputWaitPrompt(
                state,
                NODE_SYMPTOM_ALIGN_SELECT,
                ensureQuestion(question, "请选择一个症状候选项，或选择“以上都不是”。"),
                Map.of());
    }

    private List<String> retrieveSymptomCandidates(String rawSymptom) {
        // 构造查询请求
        SearchRequest request = SearchRequest.builder()
                .query(rawSymptom)
                .topK(Math.max(1, symptomAlignProperties.getVectorTopK()))
                .similarityThreshold(symptomAlignProperties.getVectorThreshold())
                .build();
        // 查询症状知识库
        // TODO symptomVectorStore.similaritySearch(request);
        List<Document> documents = null;
        if (CollectionUtils.isEmpty(documents)) {
            return List.of();
        }
        List<String> candidates = documents.stream()
                .map(Document::getText)
                .filter(this::hasText)
                .collect(Collectors.toCollection(ArrayList::new));

        int keep = Math.max(1, symptomAlignProperties.getRerankTopK());
        if (candidates.size() > keep) {
            // 如果归一化症状数 > 6则重排
            // TODO rerank(rawSymptom, candidates);
            candidates = null;
        }
        return candidates.size() > keep ? new ArrayList<>(candidates.subList(0, keep)) : candidates;
    }

    private List<String> rerank(String query, List<String> candidates) {

        List<Document> docs = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            // 针对知识库中查询出的症状构造文档
            docs.add(Document.builder()
                    .id("symptom-" + i)
                    .text(candidates.get(i))
                    .build());
        }
        // 发起重排请求
        // TODO rerankModel.call(new RerankRequest(query, docs)).getResults();
        List<DocumentWithScore> results = null;
        // list中存放重排之后的候选症状名
        List<String> sorted = new ArrayList<>();
        for (DocumentWithScore result : results) {
            String text = result.getOutput().getText();
            if (hasText(text) && !sorted.contains(text)) {
                sorted.add(text);
            }
        }
        return sorted.isEmpty() ? candidates : sorted;
    }

    private String buildSelectionQuestion(ConsultationState.SymptomAlignmentSpan span, int index, int total) {
        List<String> candidates = span.getCandidateSymptoms() == null ? List.of() : span.getCandidateSymptoms();
        // 如果候选只有一个，则用户只需回答是或者否即可
        if (candidates.size() == 1) {
            return """
                    症状归一化确认 %d/%d：用户描述为「%s」。
                    是否可以归一化为「%s」？
                    1. 是
                    2. 否
                    """.formatted(index + 1, total, span.getRawSymptom(), candidates.get(0)).stripTrailing();
        }

        // 如果候选有多个，则生成多个选项让用户选择
        int noneIndex = candidates.size() + 1;
        StringBuilder builder = new StringBuilder();
        builder.append("症状归一化确认 %d/%d：用户描述为「%s」。\n".formatted(index + 1, total, span.getRawSymptom()))
                .append("请从以下候选项中选择一个（回复 1-%d 或候选名称）：\n".formatted(noneIndex));
        for (int i = 0; i < candidates.size(); i++) {
            builder.append(i + 1).append(". ").append(candidates.get(i)).append("\n");
        }
        builder.append(noneIndex).append(". 以上都不是");
        return builder.toString();
    }
}
