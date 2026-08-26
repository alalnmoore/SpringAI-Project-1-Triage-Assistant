package com.medical.assistant.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.bo.consultation.SymptomRewriteOutcome;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class SymptomAlignPrepareNode extends AbstractSymptomAlignWorkflowNode {

    private static final String SYMPTOM_REWRITE_SYSTEM_PROMPT = """
            你是问诊流程中的症状重写节点。
            你的任务不是诊断疾病，而是把已经采集到的用户表达改写成更适合医学知识图谱或向量检索的症状短语。
            只能基于输入信息改写，不要编造疾病、体征或用户没有表达过的症状。
            """.stripIndent();

    private static final String SYMPTOM_REWRITE_INSTRUCTION = """
            输入字段说明：
            - rewriteCandidates：可被改写的原始症状列表。每项包含 rawSymptom 和 symptomType。symptomType 只用于代码侧保留主诉/伴随症状类型，你不需要返回。
            - duration：症状持续时间。
            - severity：症状严重程度。
            - onset：症状起病方式或起病时间。
            - provokingFactors：诱发或加重因素。
            - relievingFactors：缓解因素。
            - symptomQuality：症状性质，例如刺痛、绞痛、烧灼样疼痛。
            - symptomLocation：症状部位。
            - radiation：放射部位或牵涉部位。
            - timeCourse：症状变化过程，例如持续、阵发、逐渐加重。
            - axillaryTemperature：腋温。
            - heartRate：心率。
            - systolicBloodPressure：收缩压。
            - spo2：血氧饱和度。

            改写方向：
            - 异常生命体征或检查数值如果能直接转换为常见症状/体征短语，可以改写，例如“体温39度”改写为“高热”。
            - 针对异常生命体征，比如腋温，心率，收缩压，血氧饱和度，如果 rewriteCandidates 中已经存在某个生命体征相对应症状，则不要再改写该生命体征，避免重复，例如已有“发热”时不要再把“体温39度”改写为“高热”。
            - OPQRST 信息如果能让原症状更适合检索，可以与原症状结合改写，例如“胸痛”结合“放射到左肩”改写为“放射性胸痛”。
            - 可以将用户的口语化症状描述改写成医学上比较规范的症状描述，比如用户说“我的胃像火烧一样疼”可以改写为“胃灼痛”
            - rawSymptom原样返回。
            - querySymptom 是改写后的检索短语，应简短、稳定、规范。
            - 只返回确实发生改写的项目；没有改写价值、或原文症状描述已经比较规范的项目不要返回，不要新增 rewriteCandidates 中不存在的症状。

            返回结构必须匹配配置的 schema；如果没有任何需要改写的项目，rewrites 返回空列表。
            """.stripIndent();

    private ReactAgent symptomRewriteAgent;

    @Override
    protected String nodeId() {
        return NODE_SYMPTOM_ALIGN_PREPARE;
    }

    @PostConstruct
    void init() {
        this.symptomRewriteAgent = createAgent(
                "consult_symptom_rewrite_agent",
                SYMPTOM_REWRITE_SYSTEM_PROMPT,
                SYMPTOM_REWRITE_INSTRUCTION,
                "symptom_rewrite",
                SymptomRewriteOutput.class);
    }

    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        ConsultationState state = readSessionState(overallState);

        // 收集当前subject的主诉症状，以及伴随症状
        // TODO collectRawSymptoms(state);
        List<SymptomRewriteCandidate> rawSymptoms = null;
        // 收集当前subject的主诉症状, 伴随症状，体征数据，其中体征数据暂且作为伴随症状
        // TODO collectRewriteCandidates(state);
        List<SymptomRewriteCandidate> rewriteCandidates = null;
        if (rewriteCandidates.isEmpty()) {
            String message = "未能提取可用的症状，请线下就医或咨询导诊台。";
            return cancelActiveCaseWithMessage(state, message, Map.of());
        }

        // 基于模型实现对主诉，伴随症状，体征数据所表示的伴随症状进行重写
        // TODO rewriteSymptomsForNormalization(state, rewriteCandidates, rawSymptoms);
        List<ConsultationState.SymptomForNormalization> symptomsForNormalization = null;

        // 将重写之后的症状集合放入CaseContext中
        state.currentCaseContext().setSymptomsForNormalization(new ArrayList<>(symptomsForNormalization));

        List<ConsultationState.SymptomAlignmentSpan> pendingSpans = new ArrayList<>();
        for (ConsultationState.SymptomForNormalization sourceSymptom : symptomsForNormalization) {
            // 针对症状集合中的每一个症状，原始症状和改写之后的检索词都尝试精确匹配
            // 判断症状本身是否是标准的描述(内存Map存储了医疗知识图谱中包含的所有标准的症状)
            // TODO resolveExactSymptomForNormalization(sourceSymptom);
            String direct = null;
            if (hasText(direct)) {
                // 如果症状本身就是标准的描述，则添加到归一化的症状集合中，该集合存储在CaseContext中
                addResolvedSymptom(state, sourceSymptom.getRawSymptom(), sourceSymptom.getQuerySymptom(), sourceSymptom.getSymptomType(),
                        direct);
                continue;
            }
            // 否则，说明症状本身不是标准的归一化描述，则添加到带归一化的症状集合中
            pendingSpans.add(newPendingSpan(sourceSymptom));
        }
        // 将未归一化的症状集合放入CaseContext对象
        state.currentCaseContext().setNormalizationPendingSpans(pendingSpans);
        return output(state, OUTCOME_CONTINUE, null, Map.of());
    }

    private String resolveExactSymptomForNormalization(ConsultationState.SymptomForNormalization sourceSymptom) {
        if (sourceSymptom == null) {
            return null;
        }
        // 取原始症状
        String rawSymptom = trimToNull(sourceSymptom.getRawSymptom());
        // 取改写后的症状
        String querySymptom = trimToNull(sourceSymptom.getQuerySymptom());
        // 先根据原始症状查，看原始症状是否是归一化症状
        String direct = resolveExactFromVocabulary(rawSymptom);
        if (hasText(direct)) {
            return direct;
        }
        if (querySymptom == null || querySymptom.equals(rawSymptom)) {
            return null;
        }
        // 再看改写后的症状是否是归一化症状
        return resolveExactFromVocabulary(querySymptom);
    }

    private String resolveExactFromVocabulary(String symptom) {
        if (!hasText(symptom) || symptomNormalizationCache == null) {
            return null;
        }
        return symptomNormalizationCache.resolveExactFromVocabulary(symptom);
    }

    private List<ConsultationState.SymptomForNormalization> rewriteSymptomsForNormalization(
            ConsultationState state,
            List<SymptomRewriteCandidate> rewriteCandidates,
            List<SymptomRewriteCandidate> rawSynptoms) {

        // 调用模型实现重写
        // TODO callSymptomRewriteForNormalization(state, rewriteCandidates);
        SymptomRewriteOutput outcome = null;

        List<SymptomRewriteItem> rewriteItems = outcome.getRewrites();
        if (outcome.getRewrites() == null) {
            rewriteItems = List.of();
        }
        // 将重写后的症状转化为SymptomForNormalization对象(多了query属性，表示重写后的症状)
        List<ConsultationState.SymptomForNormalization> rewriteSymptoms = rewriteItems.stream()
                .map(this::toSymptomForNormalization)
                .toList();
        // 为了防止模型幻觉，针对我们不存在的症状进行重写，所以我们需要对重写后的症状做判断
        // TODO mergeRewrittenSymptomsWithFallback(rewriteCandidates, rawSynptoms, rewriteSymptoms);
        return null;
    }

    private ConsultationState.SymptomAlignmentSpan newPendingSpan(
            ConsultationState.SymptomForNormalization sourceSymptom) {
        ConsultationState.SymptomAlignmentSpan span = new ConsultationState.SymptomAlignmentSpan();
        span.setRawSymptom(sourceSymptom.getRawSymptom());
        span.setQuerySymptom(sourceSymptom.getQuerySymptom());
        span.setSymptomType(sourceSymptom.getSymptomType());
        span.setCandidateSymptoms(new ArrayList<>());
        span.setSelectedSymptom(null);
        return span;
    }

    private SymptomRewriteOutput callSymptomRewriteForNormalization(ConsultationState state,

                                                                       List<SymptomRewriteCandidate> sourceSymptoms) {
        // TODO buildSymptomRewriteInput(state, sourceSymptoms);
        String input = null;
        return callStructuredAgent(
                    symptomRewriteAgent,
                    input,
                    state,
                    "symptom_rewrite",
                    SymptomRewriteOutput.class);
    }

    private List<SymptomRewriteCandidate> collectRewriteCandidates(ConsultationState state) {
        LinkedHashMap<String, SymptomRewriteCandidate> unique = new LinkedHashMap<>();
        ConsultationState.CaseContext context = state.currentCaseContext();
        if (context.getMainSymptom() != null) {
            for (String item : context.getMainSymptom()) {
                addCandidate(unique, item, SYMPTOM_TYPE_MAIN);
            }
        }
        if (context.getAccompanyingSymptoms() != null) {
            for (String item : context.getAccompanyingSymptoms()) {
                addCandidate(unique, item, SYMPTOM_TYPE_ACCOMPANYING);
            }
        }

        String vitalType = SYMPTOM_TYPE_ACCOMPANYING;
        // 生命体征只在异常时进入重写候选，避免正常数值被模型改写成“正常体温”等症状。
        Double axillaryTemperature = firstNumber(context.getAxillaryTemperature());
        if (axillaryTemperature != null && (axillaryTemperature >= 37.3 || axillaryTemperature < 35)) {
            addCandidate(unique, "腋温" + formatNumber(axillaryTemperature) + "度", vitalType);
        }
        Double spo2 = firstNumber(context.getSpo2());
        if (spo2 != null && spo2 < 95) {
            addCandidate(unique, "血氧" + formatNumber(spo2) + "%", vitalType);
        }
        Double systolicBloodPressure = firstNumber(context.getSystolicBloodPressure());
        if (systolicBloodPressure != null && (systolicBloodPressure < 90 || systolicBloodPressure >= 180)) {
            addCandidate(unique, "收缩压" + formatNumber(systolicBloodPressure) + "mmHg", vitalType);
        }
        Double heartRate = firstNumber(context.getHeartRate());
        if (heartRate != null && (heartRate < 60 || heartRate > 100)) {
            addCandidate(unique, "心率" + formatNumber(heartRate) + "次/分", vitalType);
        }
        addCandidate(unique, context.getBloodGlucose(), vitalType);
        addCandidate(unique, context.getBloodPotassium(), vitalType);
        return new ArrayList<>(unique.values());
    }

    private Double firstNumber(String value) {
        String text = trimToNull(value);
        if (text == null) {
            return null;
        }
        Matcher matcher = Pattern.compile("-?\\d+(\\.\\d+)?").matcher(text);
        return matcher.find() ? Double.parseDouble(matcher.group()) : null;
    }

    private String formatNumber(Double value) {
        return value % 1 == 0 ? String.valueOf(value.longValue()) : String.valueOf(value);
    }

    private List<SymptomRewriteCandidate> collectRawSymptoms(ConsultationState state) {
        LinkedHashMap<String, SymptomRewriteCandidate> unique = new LinkedHashMap<>();
        ConsultationState.CaseContext context = state.currentCaseContext();
        if (context.getMainSymptom() != null) {
            // 有主诉症状
            for (String item : context.getMainSymptom()) {
                addCandidate(unique, item, SYMPTOM_TYPE_MAIN);
            }
        }
        if (context.getAccompanyingSymptoms() != null) {
            // 伴随症状
            for (String item : context.getAccompanyingSymptoms()) {
                addCandidate(unique, item, SYMPTOM_TYPE_ACCOMPANYING);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private void addCandidate(Map<String, SymptomRewriteCandidate> unique,
                              String raw,
                              String symptomType) {
        if (!hasText(raw)) {
            return;
        }
        String rawText = raw.trim();
        String type = normalizeSymptomType(symptomType);
        String key = rawText + "\u0000" + type;
        unique.putIfAbsent(key, new SymptomRewriteCandidate(rawText, type));
    }

    protected String buildSymptomRewriteInput(ConsultationState state,
                                              List<SymptomRewriteCandidate> sourceSymptoms) {
        ConsultationState.CaseContext context = state.currentCaseContext();
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("rewriteCandidates", sourceSymptoms);
        input.put("duration", context.getDuration());
        input.put("severity", context.getSeverity());
        input.put("onset", context.getOnset());
        input.put("provokingFactors", context.getProvokingFactors());
        input.put("relievingFactors", context.getRelievingFactors());
        input.put("symptomQuality", context.getSymptomQuality());
        input.put("symptomLocation", context.getSymptomLocation());
        input.put("radiation", context.getRadiation());
        input.put("timeCourse", context.getTimeCourse());
        input.put("axillaryTemperature", context.getAxillaryTemperature());
        input.put("heartRate", context.getHeartRate());
        input.put("systolicBloodPressure", context.getSystolicBloodPressure());
        input.put("spo2", context.getSpo2());
        input.put("bloodGlucose", context.getBloodGlucose());
        input.put("bloodPotassium", context.getBloodPotassium());
        input.put("negativeDangerSigns", context.getNegativeDangerSigns());
        return toJson(input);
    }

    private ConsultationState.SymptomForNormalization toSymptomForNormalization(SymptomRewriteItem item) {
        ConsultationState.SymptomForNormalization value = new ConsultationState.SymptomForNormalization();
        if (item == null) {
            return value;
        }
        value.setRawSymptom(trimToNull(item.getRawSymptom()));
        value.setQuerySymptom(trimToNull(item.getQuerySymptom()));
        return value;
    }


    /*
           rewriteCandidatesSymptoms: 包含了客观体征的症状集合，重写就是针对这个集合中的症状
           rawSymptoms：只包原来的含主诉和伴随症状的症状集合
           rewrittenSymptoms: 重写之后的症状集合
     */
    private List<ConsultationState.SymptomForNormalization> mergeRewrittenSymptomsWithFallback(
            List<SymptomRewriteCandidate> rewriteCandidatesSymptoms,
            List<SymptomRewriteCandidate> rawSymptoms,
            List<ConsultationState.SymptomForNormalization> rewrittenSymptoms) {


        /*
            为了方便后续的处理，将rewriteCandidatesSymptoms转化为map，key为原始症状名称
         */
        Map<String, SymptomRewriteCandidate> sourcesByRaw
                = indexTraceableSourcesByRaw(rewriteCandidatesSymptoms);

        LinkedHashMap<String, ConsultationState.SymptomForNormalization> result = new LinkedHashMap<>();
        if (!CollectionUtils.isEmpty(rewrittenSymptoms)) {
            // 针对重写后的每一个症状，判断这个症状是不是真的是我们要重写的症状
            for (ConsultationState.SymptomForNormalization item : rewrittenSymptoms) {
                // 根据重写后的症状所对应的原始症状，判断rewriteCandidatesSymptoms中有没有
                SymptomRewriteCandidate source = sourcesByRaw.get(item.getRawSymptom());
                if (source == null) {
                    // 没有，说明这个症状是模型自己加的，忽略
                    continue;
                }
                String query = trimToNull(item.getQuerySymptom());
                if (!hasText(query) || query.equals(source.getRawSymptom())) {
                    // 如果未重写，或者重写前后一样，也认为为重写，则忽略
                    continue;
                }
                // 将真正重写过的症状添加到result中
                addSymptomForNormalization(
                        result,
                        source.getRawSymptom(),
                        query,
                        source.getSymptomType());
            }
        }
        // 兜底处理，将未改写的症状也添加到待归一化的症状集合
        for (SymptomRewriteCandidate source : rawSymptoms) {
            // 将最原始的主诉症状和伴随症状添加到result，result使用的put方法为putIfAbsent(). 所以不会覆盖已有症状
            addSymptomForNormalization(result, source.getRawSymptom(), null, source.getSymptomType());
        }
        return new ArrayList<>(result.values());
    }

    private Map<String, SymptomRewriteCandidate> indexTraceableSourcesByRaw(
            List<SymptomRewriteCandidate> traceableSources) {
        Map<String, SymptomRewriteCandidate> sourcesByRaw = new LinkedHashMap<>();
        for (SymptomRewriteCandidate source : traceableSources == null ? List.<SymptomRewriteCandidate>of() : traceableSources) {
            if (source == null || !hasText(source.getRawSymptom())) {
                continue;
            }
            sourcesByRaw.putIfAbsent(source.getRawSymptom(),source);
        }
        return sourcesByRaw;
    }

    private void addSymptomForNormalization(Map<String, ConsultationState.SymptomForNormalization> result,
                                            String rawSymptom,
                                            String querySymptom,
                                            String symptomType) {
        String raw = trimToNull(rawSymptom);
        if (!hasText(raw)) {
            return;
        }
        String type = normalizeSymptomType(symptomType);
        String key = raw + "\u0000" + type;
        ConsultationState.SymptomForNormalization value = new ConsultationState.SymptomForNormalization();
        value.setRawSymptom(raw);
        value.setQuerySymptom(trimToNull(querySymptom));
        value.setSymptomType(type);
        result.putIfAbsent(key, value);
    }

    @Data
    @NoArgsConstructor
    public static class SymptomRewriteOutput {
        @JsonPropertyDescription("Items whose raw symptom text should be rewritten for KG or vector retrieval. Empty when no rewrite is needed.")
        private List<SymptomRewriteItem> rewrites;
    }

    @Data
    @NoArgsConstructor
    static class SymptomRewriteCandidate {
        @JsonPropertyDescription("Original symptom, vital sign, or measurement text that may be rewritten.")
        private String rawSymptom;
        @JsonPropertyDescription("Source symptom type used only by workflow code to preserve MAIN or ACCOMPANYING semantics.")
        private String symptomType;

        SymptomRewriteCandidate(String rawSymptom, String symptomType) {
            this.rawSymptom = rawSymptom;
            this.symptomType = symptomType;
        }
    }

    @Data
    @NoArgsConstructor
    public static class SymptomRewriteItem {
        @JsonPropertyDescription("Original rawSymptom value copied exactly from one input rewrite candidate.")
        private String rawSymptom;
        @JsonPropertyDescription("Short stable medical retrieval phrase rewritten from rawSymptom and available context.")
        private String querySymptom;
    }
}
