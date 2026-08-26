package com.medical.assistant.bo.chat;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

public record CaseSearchCaseResult(
        String caseId,
        String subjectId,
        String caseSummary,
        String finalAdvice,
        String adviceDepartments,
        Boolean emergency,
        String caseSavedAt,
        String matchReason) {
}
