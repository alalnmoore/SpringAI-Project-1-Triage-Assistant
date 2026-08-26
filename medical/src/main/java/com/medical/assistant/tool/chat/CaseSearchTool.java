package com.medical.assistant.tool.chat;

import com.medical.assistant.bo.chat.CaseSearchCaseResult;
import com.medical.assistant.store.consultation.ConsultationSubjectStore;
import com.medical.assistant.store.history.CaseSearchStore;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
public class CaseSearchTool {

    private final CaseSearchStore searchStore;
    private final ConsultationSubjectStore subjectStore;

    public CaseSearchTool(CaseSearchStore searchStore,
                          ConsultationSubjectStore subjectStore) {
        this.searchStore = searchStore;
        this.subjectStore = subjectStore;
    }

    @Tool(
            name = "case_search_tool",
            description = "Search finalized historical triage case snapshots by subjectId, optional single date, and symptom description. The server validates subject ownership by current user. Date ranges are not supported.")
    public CaseSearchResult caseSearchTool(
            @ToolParam(description = "Confirmed subject id.", required = true)
            String subjectId,
            @ToolParam(description = "Single date in yyyy-MM-dd returned by natural_time_parse_tool.", required = false)
            String date,
            @ToolParam(description = "Symptom-related text to search in vector store.", required = true)
            String symptomText,
            ToolContext toolContext) {
        // 解析subjectId，因为toolInterceptor已经校验过，所以一定可以获取到
        Long resolvedSubjectId = parseId(subjectId);
        // 解析userId，因为toolInterceptor已经校验过，所以一定可以获取到
        String userId = currentUserId(toolContext);
        // 解析日期时间
        LocalDate parsedDate = null;
        if (date != null) {
            parsedDate = parseDate(date);
        }
        // 症状描述不能为空
        if (!hasText(symptomText)) {
            return new CaseSearchResult(false, List.of(), "Case search requires symptomText.");
        }
        // 基于symptomText语义查询，以及userId，subjectId，data元数据过滤查询满足条件的数据
        // TODO searchStore.search(userId, resolvedSubjectId, parsedDate, symptomText);
        List<CaseSearchCaseResult> cases = null;
        // 返回结果
        return new CaseSearchResult(!cases.isEmpty(),
                cases,
                // 构造一个查询结果统计数据的描述字符串
                buildSearchSummary(cases.size(), parsedDate != null));
    }

    private LocalDate parseDate(String date) {
        if (!hasText(date)) {
            return null;
        }
        try {
            return LocalDate.parse(date.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private String buildSearchSummary(int matchCount, boolean hasDateCondition) {
        if (matchCount <= 0) {
            return hasDateCondition
                    ? "No finalized historical triage case matched both the date condition and symptom description."
                    : "No finalized historical triage case matched the symptom description.";
        }
        return hasDateCondition
                ? "Found %d finalized historical triage case(s) matched by date and symptom description.".formatted(matchCount)
                : "Found %d finalized historical triage case(s) matched by symptom description.".formatted(matchCount);
    }

    private Long parseId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String currentUserId(ToolContext toolContext) {
        if (toolContext == null || toolContext.getContext() == null) {
            return "";
        }
        Object value = toolContext.getContext().get("userId");
        return value == null ? "" : String.valueOf(value);
    }

    private boolean subjectBelongsToUser(String userId, Long subjectId) {
        return subjectStore != null && subjectStore.existsActiveSubject(userId, subjectId);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public record CaseSearchResult(
            boolean found,
            List<CaseSearchCaseResult> cases,
            String summary) {
    }
}
