package com.medical.assistant.bo.consultation;

import com.medical.assistant.bo.consultation.ConsultationState;

import java.util.List;

public record SymptomRewriteOutcome(List<ConsultationState.SymptomForNormalization> symptoms,
                                    String fallbackReason) {
}
