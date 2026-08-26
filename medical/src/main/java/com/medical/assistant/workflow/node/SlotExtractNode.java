package com.medical.assistant.workflow.node;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;

import java.lang.reflect.Field;
import java.util.ArrayList;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.entity.ConsultationCaseDO;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class SlotExtractNode extends AbstractSlotWorkflowNode {

    static final String SLOT_SYSTEM_PROMPT = """
            你是医疗咨询工作流中的 NODE_SLOT_EXTRACT 节点。
            只从当前输入中抽取结构化临床事实。
            """.stripIndent();

    static final String SLOT_INSTRUCTION = """
            输入模式：
            - mode=RAW_INITIAL_EXTRACT：病例创建后的初始抽取。rawSymptom 是唯一的症状收集来源。
            - mode=FOLLOWUP_EXTRACT：只从一轮追问回答中抽取。
              question 是上一轮问题。
              latestUserMessage 是用户最新回答，也是主要的症状收集来源。
                          
            slotUpdates表示本次症状收集的结果，可以包含针对如下字段：
            - age: 年龄
            - gender: 性别
            - mainSymptom: 主诉症状数组
            - accompanyingSymptoms: 伴随症状数组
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
            
            
            字段收集规则:
            - 未收集到的字段必须省略；不要返回 null 值，也不要返回[]，""这样的空值。
            - 如果用户明确表示未知、未测量、没有或无法提供，mainSymptom 和 accompanyingSymptoms返回[]，其他字段返回""。
            - 对于mainSymptom 或 accompanyingSymptoms 将不同的症状或明确的症状短语拆分为单独的值放入症状数组，即使只有一个值。不要把持续时间、严重程度、部位或修饰词放入症状数组。
            - gender 必须为 "MALE"、"FEMALE"。
            - age必须转换为不带单位的数值字符串。例如，"8岁"、"8 years old" 和 "八岁" 都应返回 "8"。如果年龄无法转换为数值字符串。
            - severity 包括用户对严重程度的肯定或否定描述，例如“一般”“中等”“不剧烈”“没有明显加重”“没有影响日常活动”都应作为已收集到的严重程度事实返回。
            - symptomLocation 可以通过rawSymptom 或 latestUserMessage推断；例如“头痛”symptomLocation为“头部”，“腹痛”symptomLocation为“腹部”。
            - 如果既不能推断部位，也不能明确判断为无固定部位，则省略 symptomLocation。
            - 对 systolicBloodPressure，只抽取收缩压/高压值。如果用户给出 "120/80"，将 systolicBloodPressure 设为 "120 mmHg" 或 "120"；不要包含舒张压或完整的 "120/80"。
            - 不要为缺失的生命体征编造正常值。
            """.stripIndent();

    private static final List<String> SUBJECT_SLOT_FIELDS = List.of(
            "age",
            "gender");

    private static final List<String> CASE_SLOT_FIELD_NAMES = List.of(
            "mainSymptom",
            "accompanyingSymptoms",
            "duration",
            "severity",
            "onset",
            "provokingFactors",
            "relievingFactors",
            "symptomQuality",
            "symptomLocation",
            "radiation",
            "timeCourse",
            "negativeDangerSigns",
            "heartRate",
            "systolicBloodPressure",
            "spo2",
            "axillaryTemperature",
            "bloodGlucose",
            "bloodPotassium");

    // 得到每个slot对应的CaseContext中Field，以及ConsultationCaseDO中的field，以及数据类型
    private static final List<CaseSlotSpec> CASE_SLOT_SPECS = CASE_SLOT_FIELD_NAMES.stream()
            .map(SlotExtractNode::caseSlotSpec)
            .toList();
    private static final List<String> SLOT_PAYLOAD_FIELDS = slotPayloadFields();
    private ReactAgent slotExtractAgent;

    @Override
    protected String nodeId() {
        return NODE_SLOT_EXTRACT;
    }

    @PostConstruct
    void init() {
        initializeCommonAgents();
        this.slotExtractAgent = createAgent("consult_slot_extract_agent", SLOT_SYSTEM_PROMPT, SLOT_INSTRUCTION, "slot_extract", SlotExtractOutput.class);
    }


    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        ConsultationState state = readSessionState(overallState);

        // 判断当前是否是中断恢复，用户是否具有重开或者是取消本次分诊的意图
        Map<String, Object> controlOutput = resumedControlOutputIfNeeded(overallState, state);
        if (controlOutput != null) {
            return controlOutput;
        }

        // 获取本轮需要收集的症状slot列表
        // TODO state.currentCaseContext().getSlotCurrentQuestionTargets();
        List<String> activeQuestionTargets = null;
        // TODO 获取之前追问用户的问题 read(overallState, KEY_WAIT_PROMPT, String.class, null);
        String lastQuestion = null;
        // 从用户的输入中抽取本轮的症状Slot
        // TODO extractSlotState(state, readUserMessage(overallState), lastQuestion);
        SlotExtractOutput extractOutcome = null;
        // 将模型抽取的症状slot写入CaseContext对象，并且更新到数据库
        // TODO mergeSlotFields(state, extractOutcome.getSlotUpdates());

        /*
             TODO 计算本轮未收集到的症状slot集合
             computeMissingQuestionTargetsForTurn(
                activeQuestionTargets,
                extractOutcome.getSlotUpdates(),
                state.currentCaseContext().getSlotPhase());
         */

        List<String> missingSlots = null;

        // 注意，这里将missingSlots集合放入到OverAllState对象中，传递给下一个SlotPlan节点
        return output(state, OUTCOME_CONTINUE, null, Map.of("missingSlots", missingSlots));
    }

    public SlotExtractOutput extractSlotState(ConsultationState state, String userMessage, String lastQuestion) {
        // TODO 构造症状抽取的动态输入 buildSlotInput(state, userMessage, lastQuestion);
        String input = null;
        // 调用reactAgent访问模型，实现症状slot的抽取
        return callStructuredAgent(
                slotExtractAgent,
                input,
                state,
                "slot_extract",
                SlotExtractOutput.class);
    }

    protected String buildSlotInput(ConsultationState state, String userMessage, String lastQuestion) {
        ConsultationState.CaseContext context = state.currentCaseContext();
        if (SLOT_PHASE_RAW.equals(normalizeSlotPhase(context.getSlotPhase()))) {
            // 如果是RAW阶段，针对用户输入的原始症状抽取症状Slot
            return "mode: RAW_INITIAL_EXTRACT\n"
                    + "rawSymptom: " + defaultText(context.getRawSymptom()) + "\n";
        }
        // 如果是在其他阶段，追问用户相关的症状Slot
        return "mode: FOLLOWUP_EXTRACT\n"
                + "question: " + defaultText(lastQuestion) + "\n"
                + "latestUserMessage: " + defaultText(userMessage) + "\n";
    }


    // 从模型返回的响应中取出有效的症状Slot值并保存
    private void mergeSlotFields(ConsultationState state, JsonNode root) {
        ConsultationState.CaseContext context = state.currentCaseContext();
        // 将JonNode转化为Map，map的key为字段名称，value为封装了节点值的JsonNode
        // TODO collectPresentFields(root);
        Map<String, JsonNode> presentFields = null;
        // 创建用于更新case表的实体类对象
        ConsultationCaseDO caseDO = newCaseDO(state);
        // 获取本轮要收集的症状slot名称的集合
        // TODO context.getSlotCurrentQuestionTargets();
        List<String> activeQuestionTargets = null;
        // 更新年龄和性别
        // TODO mergeSubjectProfileFields(state, presentFields);
        // 从模型返回的响应中，针对抽取到的每个症状slot值，将其分别写入到CaseContext对象，以及caseDO对象中
        // TODO mergeCaseSlotFields(context, presentFields, caseDO, activeQuestionTargets);
        Boolean casePatchChanged = null;
        // 如果收集到了case slot则需要更新数据库
        if (casePatchChanged) {
            consultationCaseStore.updateSlotExtractedFields(caseDO);
        }
    }

    private void mergeSubjectProfileFields(ConsultationState state, Map<String, JsonNode> presentFields) {
        ConsultationState.Subject subject = state.currentSubject();
        boolean subjectProfileUpdated = false;
        // 如果取到了年龄
        if (presentFields.containsKey("age")) {
            String age = textValue(presentFields.get("age"));
            if (hasNumericText(age)) {
                subject.setAgeText(age);
                subjectProfileUpdated = true;
            }
        }
        // 如果取到了性别
        if (presentFields.containsKey("gender")) {
            // 如果收集到了性别
            String gender = normalizeGender(textValue(presentFields.get("gender")));
            if (hasText(gender)) {
                subject.setGender(gender);
                subjectProfileUpdated = true;
            }
        }
        if (subjectProfileUpdated) {
            // 更新数据库中病患的年龄或者性别
            consultationSubjectStore.updateSubjectAgeAndGender(subject);
        }
    }

    // 将收集到的其他症状slot的有效值写入CaseDO, 以及CaseContext对象的对应字段中
    private boolean mergeCaseSlotFields(ConsultationState.CaseContext context,
                                        Map<String, JsonNode> presentFields,
                                        ConsultationCaseDO casePatch,
                                        List<String> activeQuestionTargets) {
        // 标记是否成功收集到有效的症状slot
        boolean changed = false;
        for (CaseSlotSpec spec : CASE_SLOT_SPECS) {
            // 遍历所有的症状slot，根据症状slot名称获取对应的JsonNode
            // TODO presentFields.get(spec.slotName());
            JsonNode node = null;
            if (node == null) {
                // 如果为null，说明本轮未收集或者未收集到该症状Slot的值
                continue;
            }
            // 根据收集到的症状slot值的不同类型分别处理: 字符串类型和数组类型
            changed |= switch (spec.kind()) {
                // 将字符串类型的有效值写入CaseContex和CaseDO对象
                case TEXT -> false; // TODO applyTextSlot(spec, context, casePatch, node);
                // 将list类型的有效值写入CaseContex和CaseDO对象
                case LIST -> false; // TODO applyListSlot(spec, context, casePatch, node, activeQuestionTargets);
            };
        }
        return changed;
    }

    private boolean applyTextSlot(CaseSlotSpec spec,
                                  ConsultationState.CaseContext context,
                                  ConsultationCaseDO casePatch,
                                  JsonNode node) {
        if (node.isNull()) {
            // null表示未收集到值
            return false;
        }
        // severity 和 duration属于主诉症状，收集到的值不能为null或者""
        if ("severity".equals(spec.slotName) || "duration".equals(spec.slotName)) {
            if (!node.isTextual() || node.asText().isEmpty()) {
                // 返回false表示未收集到有效值
                return false;
            }
        }
        // 如果收集到的有效值(包括"", 因为有些症状slot用户可能会说不知道，不清楚，此时其值应为默认空值)
        String value = textValue(node);
        // 利用反射将值写入CaseContext对象中 TODO writeField(spec.contextField(), context, value);

        // 利用反射将值写入CaseDO对象中 TODO writeField(spec.patchField(), casePatch, value);
        return true;
    }

    private boolean applyListSlot(CaseSlotSpec spec,
                                  ConsultationState.CaseContext context,
                                  ConsultationCaseDO caseDO,
                                  JsonNode node,
                                  List<String> activeQuestionTargets) {

        if (node == null || node.isNull()) {
            return false;
        }

        // 读取json阶段中的list值，有可能为[]
        List<String> incoming = toSlotStringList(node);
        if (incoming.isEmpty() && "mainSymptom".equals(spec.slotName)) {
            // 如果当前的症状slot是mainSymptom，它不能是空数组
            return false;
        }

        // 读取caseContext中的字段值，有可能为null
        List<String> current = readListField(spec.contextField(), context);
        if (incoming.isEmpty()) {
            if (activeQuestionTargets != null && activeQuestionTargets.contains(spec.slotName())) {
                // 说明这个症状槽是当前要收集的症状槽，用户输入是空，则更新
                writeListSlot(spec, context, caseDO, new ArrayList<>());
                return true;
            }
            if (current == null) {
                // 这个症状槽不是当前要收集的症状槽，用户输入是空值，同时该字段的值本身也为null，才更新
                writeListSlot(spec, context, caseDO, new ArrayList<>());
                return true;
            }
            return false;
        }

        // 如果incoming不空，则合并
        List<String> merged = current == null ? new ArrayList<>() : new ArrayList<>(current);
        for (String item : incoming) {
            String text = trimToNull(item);
            if (text != null && !merged.contains(text)) {
                merged.add(text);
            }
        }
        // 合并后的list写入CaseContext和DO
        writeListSlot(spec, context, caseDO, merged);
        return true;
    }

    private void writeListSlot(CaseSlotSpec spec,
                               ConsultationState.CaseContext context,
                               ConsultationCaseDO casePatch,
                               List<String> value) {
        writeField(spec.contextField(), context, value);
        writeField(spec.patchField(), casePatch, toJson(value));
    }

    // 计算当前症状收集阶段还未收集到的症状Slot
    private List<String> computeMissingQuestionTargetsForTurn(List<String> questionTargets,
                                                              JsonNode slotPayload,
                                                              String phase) {
        if (SLOT_PHASE_RAW.equals(phase) || SLOT_PHASE_VITALS.equals(phase)) {
            // 如果是SLOT_PHASE_RAW，针对的是用户输入的原始症状收集，不存在未收集到的症状slot
            // 如果是SLOT_PHASE_VITALS，针对用户的生命体征，只收集一次，所以也米有未收集到的症状slot
            return List.of();
        }
        List<String> missing = new ArrayList<>();
        // 遍历本轮要收集的目标症状slot
        for (String target : questionTargets) {
            // 判断当前收集到的目标症状slot值是否为有效值
            if (!isTargetCollectedThisTurn(target, slotPayload, phase)) {
                // 如果未收集到有效值就添加到missing集合中
                missing.add(target);
            }
        }
        return missing;
    }

    private boolean isTargetCollectedThisTurn(String target, JsonNode slotPayload, String phase) {
        // 获取收集到的目标slot对应JsonNode
        JsonNode field = slotPayloadField(slotPayload, target);
        if (field == null || field.isNull()) {
            // 未收集到有效值
            return false;
        }

        // CORE阶段除了伴随症状可以为[]，其他的症状slot都不能为默认空值
        if (SLOT_PHASE_CORE.equals(normalizeSlotPhase(phase))) {
            if ("gender".equals(target)) {
                return isKnownGender(field.asText(null));
            }
            if ("age".equals(target)) {
                return hasNumericAge(field);
            }
            if (field.isArray()) {
                if ("mainSymptom".equals(target)) {
                    return !field.isEmpty();
                }
                // accompanyingSymptoms可以为[]
                return true;
            }
            return hasText(field.asText(null));
        }
        // 其他阶段的症状slot只要不为null，就算收集到了有效值
        return true;
    }

    private boolean hasNumericAge(JsonNode field) {
        if (field.isNumber()) {
            return true;
        }
        String text = field.asText(null);
        return text != null && text.matches(".*\\d+.*");
    }

    private boolean hasNumericText(String text) {
        return text != null && text.matches("\\d+");
    }

    private static List<String> slotPayloadFields() {
        List<String> fields = new ArrayList<>(SUBJECT_SLOT_FIELDS.size() + CASE_SLOT_FIELD_NAMES.size());
        fields.addAll(SUBJECT_SLOT_FIELDS);
        fields.addAll(CASE_SLOT_FIELD_NAMES);
        return List.copyOf(fields);
    }

    // 根据症状slot名称，获取其对应的CaseContext中的Field，以及数据库实体类对应的Field
    private static CaseSlotSpec caseSlotSpec(String slotName) {
        Field contextField = findField(ConsultationState.CaseContext.class, slotName);
        CaseSlotKind kind = caseSlotKind(slotName, contextField);
        String patchFieldName = kind == CaseSlotKind.LIST ? slotName + "Json" : slotName;
        Field patchField = findField(ConsultationCaseDO.class, patchFieldName);
        return new CaseSlotSpec(slotName, contextField, patchField, kind);
    }

    private static Field findField(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException ex) {
            throw new IllegalStateException(owner.getSimpleName() + " missing slot field: " + name, ex);
        }
    }

    private static CaseSlotKind caseSlotKind(String slotName, Field contextField) {
        Class<?> type = contextField.getType();
        if (String.class.equals(type)) {
            return CaseSlotKind.TEXT;
        }
        if (List.class.isAssignableFrom(type)) {
            return CaseSlotKind.LIST;
        }
        throw new IllegalStateException("Unsupported slot field type: " + slotName + " -> " + type.getName());
    }



    @SuppressWarnings("unchecked")
    private List<String> readListField(Field field, ConsultationState.CaseContext context) {
        Object value = readField(field, context);
        if (value == null) {
            return null;
        }
        if (value instanceof List<?> list) {
            return (List<String>) list;
        }
        throw new IllegalStateException("Expected List slot field: " + field.getName());
    }

    private Object readField(Field field, Object target) {
        try {
            return field.get(target);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException("Failed to read slot field: " + field.getName(), ex);
        }
    }

    private void writeField(Field field, Object target, Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException("Failed to write slot field: " + field.getName(), ex);
        }
    }

    /*
         讲包含了所有抽取到的字段是的json节点中的每个字段取出来放在一个Map中
         Map的key为字段名称，value为JsonNode表示字段的值
     */
    private Map<String, JsonNode> collectPresentFields(JsonNode root) {
        Map<String, JsonNode> presentFields = new LinkedHashMap<>();
        if (root == null || !root.isObject()) {
            return presentFields;
        }
        // 遍历没有个待抽取的症状slot名称
        for (String fieldName : SLOT_PAYLOAD_FIELDS) {
            // 从JsonNode中取该字段的值
            JsonNode node = root.get(fieldName);
            if (node != null && !node.isMissingNode() && !node.isNull()) {
                // 如果取到了就放入map
                presentFields.put(fieldName, node);
            }
        }
        return presentFields;
    }

    private ConsultationCaseDO newCaseDO(ConsultationState state) {
        ConsultationCaseDO patch = new ConsultationCaseDO();
        patch.setId(state.getActiveCaseId());
        patch.setWorkflowNode(NODE_SLOT_EXTRACT);
        return patch;
    }

    private String textValue(JsonNode node) {
        if (node.isTextual()) {
            return node.asText("").trim();
        }
        return node.asText("").trim();
    }

    private List<String> toSlotStringList(JsonNode node) {
        if (node.isArray()) {
            return toStringList(node);
        }
        if (node.isTextual()) {
            String text = node.asText().trim();
            if (!text.isBlank()) {
                return List.of(text);
            }
        }
        return List.of();
    }

    @Data
    @NoArgsConstructor
    public static class SlotExtractOutput {
        @JsonPropertyDescription("只包含从当前用户消息中收集到的 slot 字段。未在本轮收集到的字段请省略，不要返回 null。只有当用户明确给出未知、未测量或没有的回答时，才使用空字符串或空数组。")
        private JsonNode slotUpdates;

        public JsonNode getSlotUpdates() {
            return slotUpdates;
        }
    }

    private enum CaseSlotKind {
        TEXT,
        LIST
    }

    private record CaseSlotSpec(String slotName,
                                Field contextField,
                                Field patchField,
                                CaseSlotKind kind) {
    }

}

