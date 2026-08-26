package com.medical.assistant.bo.consultation;

import java.util.List;

public record DiseaseEvidenceResult(String disease,
                                    String diseaseDesc,
                                    String department,
                                    long hit,
                                    List<String> matchedMainSymptoms,
                                    List<String> matchedAccompanyingSymptoms,
                                    Integer mainSymptomMatchedCount,
                                    String rankReason) {
}
