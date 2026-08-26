package com.medical.assistant.workflow.node;

import com.fasterxml.jackson.databind.JsonNode;
import com.medical.assistant.bo.consultation.ConsultationState;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

abstract class AbstractSlotWorkflowNode extends AbstractConsultationWorkflowNode {

    protected static final String SLOT_PHASE_RAW = "RAW";
    protected static final String SLOT_PHASE_VITALS = "VITALS";
    protected static final String SLOT_PHASE_CORE = "CORE";
    protected static final String SLOT_PHASE_EXTENDED = "EXTENDED";
    protected static final String SLOT_PHASE_UNKNOWN = "UNKNOWN";
    protected static final String SLOT_PHASE_END = "END";
    protected static final String TARGET_AXILLARY_TEMPERATURE = "axillaryTemperature";
    protected static final String TARGET_SPO2 = "spo2";
    protected static final String TARGET_SYSTOLIC_BLOOD_PRESSURE = "systolicBloodPressure";
    protected static final String TARGET_HEART_RATE = "heartRate";
    protected static final List<String> SLOT_VITALS_TARGET_PRIORITY = List.of(
            TARGET_AXILLARY_TEMPERATURE,
            TARGET_SPO2,
            TARGET_SYSTOLIC_BLOOD_PRESSURE,
            TARGET_HEART_RATE);
    protected static final List<String> SLOT_CORE_TARGET_PRIORITY = List.of(
            "mainSymptom",
            "duration",
            "severity",
            "accompanyingSymptoms");
    protected static final List<String> SLOT_EXTENDED_TARGET_PRIORITY = List.of(
            "onset",
            "provokingFactors",
            "relievingFactors",
            "symptomQuality",
            "symptomLocation",
            "radiation",
            "timeCourse");
    protected static final Set<String> SLOT_SUPPORTED_TARGETS = Set.of(
            "gender",
            "mainSymptom",
            "duration",
            "severity",
            "age",
            "accompanyingSymptoms",
            "onset",
            "provokingFactors",
            "relievingFactors",
            "symptomQuality",
            "symptomLocation",
            "radiation",
            "timeCourse",
            TARGET_AXILLARY_TEMPERATURE,
            TARGET_SPO2,
            TARGET_SYSTOLIC_BLOOD_PRESSURE,
            TARGET_HEART_RATE);

    protected boolean isTargetCompleteInState(ConsultationState state, String phase, String target) {
        ConsultationState.CaseContext context = state.currentCaseContext();
        if (SLOT_PHASE_CORE.equals(phase)) {
            return switch (target) {
                case "mainSymptom" -> hasItems(context.getMainSymptom());
                case "duration" -> hasText(context.getDuration());
                case "severity" -> hasText(context.getSeverity());
                case "age" -> hasSubjectAge(state);
                case "gender" -> hasSubjectGender(state);
                case "accompanyingSymptoms" -> context.getAccompanyingSymptoms() != null;
                default -> hasNonEmptySlotValue(state, target);
            };
        }
        if (SLOT_PHASE_EXTENDED.equals(phase)) {
            return switch (target) {
                case "onset" -> context.getOnset() != null;
                case "provokingFactors" -> context.getProvokingFactors() != null;
                case "relievingFactors" -> context.getRelievingFactors() != null;
                case "symptomQuality" -> context.getSymptomQuality() != null;
                case "symptomLocation" -> context.getSymptomLocation() != null;
                case "radiation" -> context.getRadiation() != null;
                case "timeCourse" -> context.getTimeCourse() != null;
                default -> hasNonEmptySlotValue(state, target);
            };
        }
        return hasNonEmptySlotValue(state, target);
    }

    protected String phaseForTarget(String target) {
        if (SLOT_CORE_TARGET_PRIORITY.contains(target) || "age".equals(target) || "gender".equals(target)) {
            return SLOT_PHASE_CORE;
        }
        if (SLOT_EXTENDED_TARGET_PRIORITY.contains(target)) {
            return SLOT_PHASE_EXTENDED;
        }
        if (isVitalTarget(target)) {
            return SLOT_PHASE_VITALS;
        }
        return SLOT_PHASE_UNKNOWN;
    }

    protected boolean hasNonEmptySlotValue(ConsultationState state, String target) {
        ConsultationState.CaseContext context = state.currentCaseContext();
        return switch (target) {
            case "mainSymptom" -> hasItems(context.getMainSymptom());
            case "duration" -> hasText(context.getDuration());
            case "severity" -> hasText(context.getSeverity());
            case "age" -> hasSubjectAge(state);
            case "gender" -> hasSubjectGender(state);
            case "accompanyingSymptoms" -> hasItems(context.getAccompanyingSymptoms());
            case "onset" -> hasText(context.getOnset());
            case "provokingFactors" -> hasItems(context.getProvokingFactors());
            case "relievingFactors" -> hasItems(context.getRelievingFactors());
            case "symptomQuality" -> hasText(context.getSymptomQuality());
            case "symptomLocation" -> hasText(context.getSymptomLocation());
            case "radiation" -> hasText(context.getRadiation());
            case "timeCourse" -> hasText(context.getTimeCourse());
            case TARGET_AXILLARY_TEMPERATURE -> hasText(context.getAxillaryTemperature());
            case TARGET_SPO2 -> hasText(context.getSpo2());
            case TARGET_SYSTOLIC_BLOOD_PRESSURE -> hasText(context.getSystolicBloodPressure());
            case TARGET_HEART_RATE -> hasText(context.getHeartRate());
            default -> true;
        };
    }

    protected boolean hasItems(List<String> values) {
        return values != null && !values.isEmpty();
    }

    protected boolean hasSubjectAge(ConsultationState state) {
        ConsultationState.Subject subject = state.currentSubject();
        return subject != null && hasText(subject.getRealAge());
    }

    protected boolean hasSubjectGender(ConsultationState state) {
        ConsultationState.Subject subject = state.currentSubject();
        return subject != null && isKnownGender(subject.getGender());
    }

    protected boolean isKnownGender(String value) {
        String normalized = normalizeGender(value);
        return "MALE".equals(normalized) || "FEMALE".equals(normalized);
    }

    protected String normalizeGender(String value) {
        String normalized = trimToNull(value);
        if (isBlank(normalized)) {
            return null;
        }
        String compact = normalized.replace(" ", "")
                .replace("_", "")
                .replace("-", "")
                .toLowerCase(Locale.ROOT);
        if ("male".equals(compact)
                || "m".equals(compact)
                || "\u7537".equals(compact)
                || "\u7537\u6027".equals(compact)
                || "\u7537\u5b69".equals(compact)
                || "\u7537\u5b69\u5b50".equals(compact)
                || "boy".equals(compact)
                || "man".equals(compact)) {
            return "MALE";
        }
        if ("female".equals(compact)
                || "f".equals(compact)
                || "\u5973".equals(compact)
                || "\u5973\u6027".equals(compact)
                || "\u5973\u5b69".equals(compact)
                || "\u5973\u5b69\u5b50".equals(compact)
                || "girl".equals(compact)
                || "woman".equals(compact)) {
            return "FEMALE";
        }
        return null;
    }

    protected List<String> computeMissingQuestionTargetsFromState(List<String> questionTargets, ConsultationState state) {
        if (questionTargets.isEmpty()) {
            return List.of();
        }
        List<String> missing = new ArrayList<>();
        for (String target : questionTargets) {
            if (!isTargetCompleteInState(state, phaseForTarget(target), target)) {
                missing.add(target);
            }
        }
        return missing;
    }

    protected List<String> normalizeSupportedTargets(List<String> targets) {
        if (targets == null || targets.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String target : targets) {
            String normalized = trimToNull(target);
            if (normalized != null && SLOT_SUPPORTED_TARGETS.contains(normalized)) {
                unique.add(normalized);
            }
        }
        return new ArrayList<>(unique);
    }

    protected List<String> constrainQuestionTargets(List<String> requestedTargets, List<String> plannedTargets) {
        List<String> planned = normalizeSupportedTargets(plannedTargets);
        if (planned.isEmpty()) {
            return List.of();
        }
        List<String> requested = normalizeSupportedTargets(requestedTargets);
        if (requested.isEmpty()) {
            return planned;
        }
        LinkedHashSet<String> allowed = new LinkedHashSet<>();
        Set<String> plannedSet = Set.copyOf(planned);
        for (String target : requested) {
            if (plannedSet.contains(target)) {
                allowed.add(target);
            }
        }
        if (allowed.isEmpty()) {
            return planned;
        }
        return new ArrayList<>(allowed);
    }

    protected JsonNode slotPayloadField(JsonNode slotPayload, String target) {
        if (slotPayload == null || !slotPayload.isObject() || isBlank(target)) {
            return null;
        }
        JsonNode field = slotPayload.get(target);
        if (field == null || field.isMissingNode() || field.isNull()) {
            return null;
        }
        return field;
    }

    protected List<String> readTargetsFromExtra(Object rawValue, List<String> fallback) {
        if (!(rawValue instanceof List<?> list)) {
            return normalizeSupportedTargets(fallback);
        }
        List<String> values = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof String text) {
                String normalized = trimToNull(text);
                if (normalized != null) {
                    values.add(normalized);
                }
            }
        }
        return normalizeSupportedTargets(values);
    }

    protected List<String> readStringListFromExtra(Object rawValue) {
        if (!(rawValue instanceof List<?> list)) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof String text) {
                String normalized = trimToNull(text);
                if (normalized != null) {
                    values.add(normalized);
                }
            }
        }
        return values;
    }

    protected boolean readBooleanFromExtra(Object rawValue) {
        if (rawValue instanceof Boolean value) {
            return value;
        }
        if (rawValue instanceof String text) {
            return Boolean.parseBoolean(text);
        }
        return false;
    }

    protected void clearCurrentQuestionTargets(ConsultationState state) {
        state.currentCaseContext().setSlotCurrentQuestionTargets(new ArrayList<>());
    }

    protected String normalizeSlotPhase(String phase) {
        String normalized = trimToNull(phase);
        if (normalized == null) {
            return SLOT_PHASE_RAW;
        }
        return normalized.toUpperCase(Locale.ROOT);
    }

    protected String defaultQuestionForTargets(List<String> targets) {
        if (targets == null || targets.isEmpty()) {
            return "请补充分诊所需的信息。";
        }
        if (targets.stream().anyMatch(this::isVitalTarget)) {
            return "请补充这些测量值：" + String.join("、", toQuestionLabels(targets))
                    + "。如果暂时没有数据，可以分别回答“不知道”。";
        }
        return "请补充这些信息：" + String.join("、", toQuestionLabels(targets)) + "。";
    }

    protected boolean isVitalTarget(String target) {
        return TARGET_AXILLARY_TEMPERATURE.equals(target)
                || TARGET_SPO2.equals(target)
                || TARGET_SYSTOLIC_BLOOD_PRESSURE.equals(target)
                || TARGET_HEART_RATE.equals(target);
    }

    protected List<String> toQuestionLabels(List<String> targets) {
        List<String> labels = new ArrayList<>();
        for (String target : normalizeSupportedTargets(targets)) {
            labels.add(targetToQuestionLabel(target));
        }
        return labels;
    }

    protected String targetToQuestionLabel(String target) {
        return switch (target) {
            case "mainSymptom" -> "主诉症状";
            case "duration" -> "持续时间";
            case "severity" -> "严重程度";
            case "age" -> "年龄";
            case "accompanyingSymptoms" -> "伴随症状";
            case "onset" -> "起病方式";
            case "provokingFactors" -> "诱发因素";
            case "relievingFactors" -> "缓解因素";
            case "symptomQuality" -> "症状性质";
            case "symptomLocation" -> "症状部位";
            case "radiation" -> "放射部位";
            case "timeCourse" -> "变化过程";
            case TARGET_AXILLARY_TEMPERATURE -> "体温";
            case TARGET_SPO2 -> "血氧饱和度";
            case TARGET_SYSTOLIC_BLOOD_PRESSURE -> "收缩压";
            case TARGET_HEART_RATE -> "心率";
            default -> target;
        };
    }

    protected int defaultInt(Integer value) {
        return value == null ? 0 : value;
    }


}
