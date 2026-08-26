package com.medical.assistant.bo.agent;

import java.util.List;

public record TriageWorkflowResult(String subjectName,
                                   String subjectAgeText,
                                   String subjectGender,
                                   String rawSymptom,
                                   List<String> normalizedSymptomDetails,
                                   Boolean emergency,
                                   List<String> adviceDepartments,
                                   String finalAdvice) {
}
