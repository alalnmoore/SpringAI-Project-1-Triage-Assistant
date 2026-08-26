package com.medical.assistant.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.bo.consultation.DiseaseEvidenceResult;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class RetrieveEvidenceNode extends AbstractConsultationWorkflowNode {

    private static final int RAW_DISEASE_LIMIT = 100;
    private static final int DEPARTMENT_TOP_DISEASE_COUNT = 3;
    private static final Pattern AGE_NUMBER_PATTERN = Pattern.compile("\\d+");

    @Override
    protected String nodeId() {
        return NODE_RETRIEVE_EVIDENCE;
    }

    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        ConsultationState state = readSessionState(overallState);
        // 查询医疗知识图谱，找到最有可能的科室
        // TODO retrieveEvidenceByTool(state)
        List<String> departments = null;
        if (departments.isEmpty()) {
            String message = "未检索到可靠证据，请线下就医以进一步明确情况。";
            return cancelActiveCaseWithMessage(state, message, Map.of());
        }
        state.currentCaseContext().setAdviceDepartments(departments);
        // 更新数据库
        // TODO consultationCaseStore.updateAdviceDepartments(state, departments, nodeId());
        return output(state, OUTCOME_CONTINUE, null, Map.of());
    }

    public List<String> retrieveEvidenceByTool(ConsultationState state) {
        List<ConsultationState.ResolvedSymptom> details = state.currentCaseContext().getNormalizedSymptomDetails();
        String gender = state.currentSubject().getGender();
        String age = state.currentSubject().getRealAge();
        // 获取归一化症状结合
        List<String> normalizedSymptoms = new ArrayList<>(state.currentCaseContext().getNormalizedConfirmedSymptoms());
        // 主诉症状集合
        List<String> normalizedMainSymptoms = new ArrayList<>();
        // 伴随症状集合
        List<String> normalizedAccompanyingSymptoms = new ArrayList<>();
        // 分别获取主诉症状和伴随症状集合
        collectNormalizedSymptomsByType(details, normalizedMainSymptoms, normalizedAccompanyingSymptoms);
        // 查询出最有可能的科室
        // TODO retrieveKgEvidence(gender, age, normalizedSymptoms, normalizedMainSymptoms, normalizedAccompanyingSymptoms);
        return null;
    }

    private List<String> retrieveKgEvidence(String gender, String age,
                                                           List<String> normalizedSymptoms,
                                                           List<String> normalizedMainSymptoms,
                                                           List<String> normalizedAccompanyingSymptoms) {

        // 从知识库中查询命中了主诉症状的疾病及其对应的科室信息
        List<DiseaseEvidenceResult> rawResults = kgStore.searchDiseaseEvidenceBySymptoms(
                normalizedSymptoms,
                normalizedMainSymptoms,
                normalizedAccompanyingSymptoms,
                RAW_DISEASE_LIMIT);
        if (CollectionUtils.isEmpty(rawResults)) {
            return List.of();
        }
        // 根据患者画像过滤一些不合适的疾病
        List<DiseaseEvidenceResult> subjectMatched = rawResults.stream()
                // TDDO .filter(result -> matchesSubjectProfile(gender, age, result))
                .collect(Collectors.toList());
        if (CollectionUtils.isEmpty(subjectMatched)) {
            return List.of();
        }

        /*
             以科室为单位对疾病数据做聚合：
             1. 分别算出同一个科室的疾病中，最高命中主诉的数量topMainHit, 最高命中症状数量topHit，
                以及top3MainHit，top3MainHitSum
             2. 科室排序，顺序为： top3MainHitSum，top3MainHit，topMainHit，topHit
             3. 取排名前3的科室
         */
        // TODO scoreDepartments(subjectMatched);
        List<String> departments = null;

        return departments;
    }

    private boolean matchesSubjectProfile(String gender, String age, DiseaseEvidenceResult result) {
        return matchesSubjectGender(gender, result) && matchesSubjectAge(age, result);
    }

    private boolean matchesSubjectGender(String gender, DiseaseEvidenceResult result) {
        String department = trimToEmpty(result.department());
        if ("MALE".equals(gender)) {
            return !department.contains("妇")
                    && !department.contains("产")
                    && !department.contains("乳腺")
                    && !department.contains("宫颈");
        }
        if ("FEMALE".equals(gender)) {
            return !department.contains("男科");
        }
        return true;
    }

    private boolean matchesSubjectAge(String age, DiseaseEvidenceResult result) {
        Integer years = parseAgeYears(age);
        if (years != null && years >= 18) {
            String department = trimToEmpty(result.department());
            return !department.contains("儿科")
                    && !department.contains("小儿")
                    && !department.contains("儿童");
        }
        return true;
    }

    private Integer parseAgeYears(String age) {
        Matcher matcher = AGE_NUMBER_PATTERN.matcher(trimToEmpty(age));
        if (!matcher.find()) {
            return null;
        }
        return Integer.valueOf(matcher.group());
    }

    private List<String> scoreDepartments(List<DiseaseEvidenceResult> diseases) {
        // 按照科室构造Map, key为科室名称，value为科室包含的疾病列表
        // TODO diseases.stream().collect(Collectors.groupingBy(disease -> disease.department()));
        Map<String, List<DiseaseEvidenceResult>> byDepartment = null;

        // 计算每个科室的top3MainHitSum，top3HitSum，maxMainHit，maxHit
        return byDepartment.entrySet().stream()
                .map(entry -> {
                    // 针对同一个科室的疾病按照mainSymptomMatchedCount排序
                    List<DiseaseEvidenceResult> mainSymptomSorted = entry.getValue().stream()
                            .sorted(Comparator.comparingLong(DiseaseEvidenceResult::mainSymptomMatchedCount).reversed())
                            .toList();
                    // 针对同一个科室的疾病按照hit总命中症状数排序
                    List<DiseaseEvidenceResult> allSymptomSorted = entry.getValue().stream()
                            .sorted(Comparator.comparingLong(DiseaseEvidenceResult::hit).reversed())
                            .toList();
                    // 获取科室最高的mainSymptomMatchedCount
                    DiseaseEvidenceResult topMain = mainSymptomSorted.get(0);
                    // 获取科室最高的hit
                    DiseaseEvidenceResult topAll = allSymptomSorted.get(0);
                    // 获取科室排名前三的mainSymptomMatchedCount之和
                    long top3HitSum = allSymptomSorted.stream().limit(DEPARTMENT_TOP_DISEASE_COUNT).mapToLong(DiseaseEvidenceResult::hit).sum();
                    // 获取科室排名前三的hit之和
                    long top3MainHitSum = mainSymptomSorted.stream().limit(DEPARTMENT_TOP_DISEASE_COUNT).mapToLong(DiseaseEvidenceResult::mainSymptomMatchedCount).sum();


                    return new DepartmentScore(entry.getKey(),
                            // 科室最高主诉命中数
                            topMain.mainSymptomMatchedCount(),
                            // 科室命中症状最高命中数
                            topAll.hit(),
                            // 科室top3最高主诉命中数
                            top3MainHitSum,
                            // 科室top3症状最高命中数
                            top3HitSum);

                })
                // TODO 针对科室，按照top3MainHitSum，top3HitSum，maxMainHit，maxHit的顺序排序
//                .sorted(
//                        Comparator
//                            .comparingLong(DepartmentScore::top3MainHitSum).reversed()
//                            .thenComparing(Comparator.comparingLong(DepartmentScore::top3HitSum).reversed())
//                            .thenComparing(Comparator.comparingLong(DepartmentScore::maxMainHit).reversed())
//                            .thenComparing(Comparator.comparingLong(DepartmentScore::maxHit).reversed()))
                // 取排名前3的科室
                // TODO .limit(DEPARTMENT_TOP_DISEASE_COUNT)
                .map(departmentScore -> departmentScore.department())
                .collect(Collectors.toList());
    }


    private void collectNormalizedSymptomsByType(List<ConsultationState.ResolvedSymptom> details,
                                                 List<String> mainSymptoms,
                                                 List<String> accompanyingSymptoms) {
        if (details == null || details.isEmpty()) {
            return;
        }
        for (ConsultationState.ResolvedSymptom detail : details) {
            String normalized = detail.getNormalizedSymptom().trim();
            if ("ACCOMPANYING".equalsIgnoreCase(defaultText(detail.getSymptomType()))) {
                addIfAbsent(accompanyingSymptoms, normalized);
            } else {
                addIfAbsent(mainSymptoms, normalized);
            }
        }
    }

    private void addIfAbsent(List<String> values, String value) {
        if (!values.contains(value)) {
            values.add(value);
        }
    }

    private String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    @Data
    @NoArgsConstructor
    public static class RetrieveEvidenceOutput {
        @JsonPropertyDescription("按照症状匹配优先、同等匹配度内重症优先排序后的疾病名称。只能包含输入中的疾病名称。")
        private List<String> orderedDiseases;
    }

    private record DepartmentScore(String department, long maxMainHit, long maxHit, long top3MainHitSum,
                                   long top3HitSum) {
    }

}
