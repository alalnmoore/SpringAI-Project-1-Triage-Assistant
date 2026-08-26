package com.medical.assistant.workflow.node;

import com.medical.assistant.bo.consultation.ConsultationState;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

abstract class AbstractSymptomAlignWorkflowNode extends AbstractConsultationWorkflowNode {

    protected static final String SYMPTOM_TYPE_MAIN = "MAIN";
    protected static final String SYMPTOM_TYPE_ACCOMPANYING = "ACCOMPANYING";

    protected String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    protected void addResolvedSymptom(ConsultationState state,
                                      String rawSymptom,
                                      String querySymptom,
                                      String symptomType,
                                      String normalizedSymptom) {
        ConsultationState.ResolvedSymptom detail = new ConsultationState.ResolvedSymptom();
        detail.setRawSymptom(rawSymptom);
        detail.setQuerySymptom(firstNonBlank(querySymptom, rawSymptom));
        detail.setSymptomType(symptomType);
        detail.setNormalizedSymptom(normalizedSymptom);

        // 添加到归一化症状详情集合中
        List<ConsultationState.ResolvedSymptom> details = state.currentCaseContext().getNormalizedSymptomDetails();
        if (details == null) {
            details = new ArrayList<>();
            state.currentCaseContext().setNormalizedSymptomDetails(details);
        }
        // 判断是否是重复的归一化症状，如果是重复的则不添加
        if (containsResolvedSymptom(details, detail)) {
            return;
        }
        details.add(detail);
        // 添加到归一化症状列表中
        state.currentCaseContext().getNormalizedConfirmedSymptoms().add(normalizedSymptom.trim());
    }

    // 对待添加的归一化症状去重
    private boolean containsResolvedSymptom(List<ConsultationState.ResolvedSymptom> details,
                                            ConsultationState.ResolvedSymptom candidate) {
        for (ConsultationState.ResolvedSymptom detail : details) {
            String existing = detail.getNormalizedSymptom();
            String incoming = candidate.getNormalizedSymptom();
            if (!normalizeSymptomType(detail.getSymptomType())
                    .equals(normalizeSymptomType(candidate.getSymptomType()))) {
                // 类型不同
                continue;
            }

            String existingQuery = trimToNull(detail.getQuerySymptom());
            String incomingQuery = trimToNull(candidate.getQuerySymptom());
            // 如果重写之后的症状相同
            if (existingQuery != null && existingQuery.equals(incomingQuery)) {
                return true;
            }

            if (existing != null && existing.equals(incoming)) {
                // 如果归一化后的症状相同
                return true;
            }

        }
        return false;
    }

    protected String normalizeSymptomType(String symptomType) {
        if (SYMPTOM_TYPE_ACCOMPANYING.equalsIgnoreCase(firstNonBlank(symptomType))) {
            return SYMPTOM_TYPE_ACCOMPANYING;
        }
        return SYMPTOM_TYPE_MAIN;
    }
}
