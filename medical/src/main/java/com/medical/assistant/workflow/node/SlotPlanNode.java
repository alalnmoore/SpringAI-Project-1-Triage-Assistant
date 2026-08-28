package com.medical.assistant.workflow.node;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.medical.assistant.bo.consultation.ConsultationState;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class SlotPlanNode extends AbstractSlotWorkflowNode {

    private static final int SLOT_PHASE_BATCH_SIZE = 3;
    private static final int SLOT_MAX_QUESTION_ROUNDS = 5;
    private static final String SLOT_PLAN_STOP_SYSTEM_PROMPT_CN = """
            你是医疗分诊工作流中的 NODE_SLOT_PLAN 节点。
            在必需的核心症状事实已经完整后，判断 slot 收集是否可以停止。
            不要抽取事实，不要提问，不要路由工作流，也不要提供医疗建议。
            """.stripIndent();

    private static final String SLOT_PLAN_STOP_INSTRUCTION_CN = """
            调用此检查前，核心字段已经完整。
            症状slot收集分为以下几个阶段：
            - VITALS阶段: 收集axillaryTemperature、spo2、systolicBloodPressure 和 heartRate 是生命体征；对于发热、呼吸困难、胸痛、严重疼痛、创伤、儿童、老年患者或严重程度不确定的情况，异常或缺失的生命体征可能具有临床重要性。
            - CORE阶段：收集mainSymptom、duration、severity、accompanyingSymptoms 是必需的核心主诉事实。
            - OPQRST阶段: onset、provokingFactors、relievingFactors、symptomQuality、symptomLocation、radiation 和 timeCourse，是可选的OPQRST细节，用于补充症状的发生方式、诱发或缓解因素、性质、部位、放射和变化过程，并判断这些信息是否可能影响急症风险评估。。
            slotPhase表示当前slot收集的阶段
            输入包含 triageCriteria，其中有急诊分诊级别和人工评估指标。
            collectedSlots 中的空字符串和空数组，是已经收集到的明确“无/阴性”回答，不是缺失值。
            只有当 collectedSlots 已足够支持下游急症评估和症状归一化时，才返回 stopCollection=true。
            扩展信息补充是可选的；当当前主诉简单且临床上已经清楚时，不要要求每个 OPQRST 字段都完整。
            """.stripIndent();

    private static final String TRIAGE_CRITERIA_CN_JSON = """
            {
              "分级标准": [
                {
                  "级别": "1级",
                  "患者特征": "急危",
                  "级别描述": "正在或即将发生的生命威胁或病情恶化，需要立即进行积极干预",
                  "客观评估指标": [
                    "心率 > 180次/min或 < 40次/min",
                    "收缩压 < 70 mmHg/急性血压降低，较平素血压低30~60 mmHg",
                    "SpO2 < 80%且呼吸急促（经吸氧不能改善，既往无COPD病史）",
                    "腋温 > 41℃",
                    "POCT指标 血糖 < 3.33 mmol/L",
                    "血钾 > 7.0 mmol/L"
                  ],
                  "人工评定指标": [
                    "心博/呼吸停止或节律不稳定",
                    "气道不能维持",
                    "休克",
                    "明确心肌梗死",
                    "急性意识障碍/无反应或仅有疼痛刺激反应（GCS < 9）",
                    "癫痫持续状态",
                    "复合伤（需要快速团队应对）",
                    "急性药物过量",
                    "严重的精神行为异常，正在进行的自伤或他伤行为，需立即药物控制者",
                    "严重休克的儿童/婴儿",
                    "小儿惊厥等"
                  ]
                },
                {
                  "级别": "2级",
                  "患者特征": "急重",
                  "级别描述": "病情危重或迅速恶化，如短时间内不能进行治疗则危及生命或造成严重的器官功能衰竭；或者短时间内进行治疗可对预后产生重大影响，比如溶栓、解毒等",
                  "客观评估指标": [
                    "心率:150~180次/min或40~50次/min",
                    "收缩压： > 200 mmHg或70~80 mmHg",
                    "SpO2：80%~90%且呼吸急促（经吸氧不能改善）",
                    "发热伴粒细胞减少",
                    "POCT指标 ECG提示急性心肌梗死"
                  ],
                  "人工评定指标": [
                    "气道风险:严重呼吸困难/气道不能保护",
                    "循环障碍，皮肤湿冷花斑，灌注差/怀疑脓毒症",
                    "昏睡（强烈刺激下有防御反应）",
                    "急性脑卒中",
                    "类似心脏因素的胸痛",
                    "不明原因的严重疼痛伴大汗（脐以上）",
                    "胸腹疼痛，已有证据表明或高度怀疑以下疾病：急性心梗、急性肺栓塞、主动脉夹层、主动脉瘤、急性心肌炎/心包炎、心包积液、异位妊娠、消化道穿孔、睾丸扭转",
                    "所有原因所致严重疼痛（7~10分）",
                    "活动性或严重失血",
                    "严重的局部创伤-大的骨折、截肢",
                    "过量接触或摄入药物、毒物、化学物质、放射物质等",
                    "严重的精神行为异常（暴力或攻击），直接威胁自身或他人, 需要被约束"
                  ]
                },
                {
                  "级别": "3级",
                  "患者特征": "急症",
                  "级别描述": "存在潜在的生命威胁，如短时间内不进行干预，病情可进展至威胁生命或产生十分不利的结局",
                  "客观评估指标": [
                    "心率：100~150次/min或50~55次/min",
                    "收缩压180~200 mmHg或80~90 mmHg",
                    "SpO2：90%~94%且呼吸急促（经吸氧不能改善）"
                  ],
                  "人工评定指标": [
                    "急性哮喘，但血压、脉搏稳定",
                    "嗜睡（可唤醒，无刺激情况下转入睡眠）",
                    "间断癫痫发作",
                    "中等程度的非心源性胸痛",
                    "中等程度或年龄 > 65岁无高危因素的腹痛",
                    "任何原因出现的中重度疼痛，需要止疼（4~6分）",
                    "任何原因导致的中度失血",
                    "头外伤",
                    "中等程度外伤，肢体感觉运动异常",
                    "持续呕吐/脱水",
                    "精神行为异常：有自残风险/急性精神错乱或思维混乱/焦虑/抑郁/潜在的攻击性",
                    "稳定的新生儿"
                  ]
                },
                {
                  "级别": "4级",
                  "患者特征": "亚急症",
                  "级别描述": "存在潜在的严重性，如患者一定时间内没有给予治疗，患者情况可能会恶化或出现不利的结局；以及症状将会加重或持续时间延长",
                  "客观评估指标": [
                    "生命体征平稳"
                  ],
                  "人工评定指标": [
                    "吸入异物，无呼吸困难",
                    "吞咽困难，无呼吸困难",
                    "呕吐或腹泻，无脱水",
                    "中等程度疼痛，有一些危险特征",
                    "无肋骨疼痛或呼吸困难的胸部损伤",
                    "非特异性轻度腹痛",
                    "轻微出血",
                    "轻微头部损伤，无意识丧失",
                    "小的肢体创伤，生命体征正常，轻中度疼痛",
                    "关节热胀，轻度肿痛",
                    "精神行为异常，但对自身或他人无直接威胁"
                  ]
                },
                {
                  "级别": "5级",
                  "患者特征": "非急症",
                  "级别描述": "慢性或非常轻微的症状，即便等待一段时间再进行治疗也不会对结局产生大的影响",
                  "客观评估指标": [
                    "生命体征平稳"
                  ],
                  "人工评定指标": [
                    "病情稳定，症状轻微",
                    "低危病史且目前无症状或症状轻微",
                    "无危险特征的微疼痛",
                    "微小伤口-不需要缝合的小的擦伤、裂伤",
                    "熟悉的有慢性症状患者",
                    "轻微的精神行为异常",
                    "稳定恢复期或无症状患者复诊/仅开药",
                    "仅开具医疗证明"
                  ]
                }
              ],
              "备注": "患者级别以其中任一最高级别指标确定；1mmHg=0.133kPa"
            }
            """.stripIndent();

    private ReactAgent slotPlanStopAgent;

    @PostConstruct
    void init() {
        initializeCommonAgents();
        this.slotPlanStopAgent = createAgent(
                "consult_slot_plan_stop_agent",
                SLOT_PLAN_STOP_SYSTEM_PROMPT_CN,
                SLOT_PLAN_STOP_INSTRUCTION_CN,
                "slot_plan_stop",
                SlotStopOutput.class);
    }

    @Override
    protected String nodeId() {
        return NODE_SLOT_PLAN;
    }


    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        ConsultationState state = readSessionState(overallState);

        // 获取有SlotExtract节点计算出的missingSlot
        List<String> missingSlots = read(overallState, "missingSlots", List.class, List.of());

        // 计算是否还有下一轮收集，如果还有的话，计算出下一轮要收集的目标症状slot集合
        SlotPlanDecision decision = planSlotCollection(state, missingSlots);

        // 如果发现追问轮次达到上限，或者无效追问次数达到上限，则终止分诊流程
        if (decision.decision() == SlotPlanDecisionType.CANCEL) {
            // 更新case表数据
            markActiveCaseTerminal(state, OUTCOME_CANCEL, decision.finalMessage());
            // 更新conversation表数据
            return terminalOutput(state, OUTCOME_CANCEL, decision.finalMessage(), Map.of());
        }

        // CONTINUE_DOWNSTREAM：所有 slot 收集完毕，进入归一化阶段
        if (decision.decision() == SlotPlanDecisionType.CONTINUE_DOWNSTREAM) {
            return output(state, OUTCOME_FINALIZE, null, Map.of());
        }

        // ASK_MORE：继续追问
        return output(state, OUTCOME_CONTINUE, null, Map.of());
    }


    protected boolean shouldStopCollectionAfterCoreComplete(ConsultationState state) {
        String input = buildSlotPlanStopInput(state);
        SlotStopOutput output = callStructuredAgent(
                slotPlanStopAgent,
                input,
                state,
                "slot_plan_stop",
                SlotStopOutput.class);
        return output != null && Boolean.TRUE.equals(output.getStopCollection());
    }

    protected SlotPlanDecision planSlotCollection(ConsultationState state,
                                                  List<String> missingSlots) {
        ConsultationState.CaseContext context = state.currentCaseContext();
        boolean rawPhase = SLOT_PHASE_RAW.equals(normalizeSlotPhase(context.getSlotPhase()));
        if (rawPhase) {
            // 如果是raw阶段，则计算下一个阶段
            List<String> pendingTargets = computePendingTargetsByPhase(state, SLOT_PHASE_VITALS);
            if (!pendingTargets.isEmpty()) {
                // 如果生命体征数据还未收集完全，则下一个阶段就是SLOT_PHASE_VITALS
                context.setSlotPhase(SLOT_PHASE_VITALS);
                context.setSlotRoundCount(defaultInt(context.getSlotRoundCount()) + 1);
                context.setSlotCurrentQuestionTargets(new ArrayList<>(pendingTargets));
                return SlotPlanDecision.askMore(
                        SLOT_PHASE_VITALS,
                        pendingTargets,
                        "initial_" + SLOT_PHASE_VITALS.toLowerCase() + "_targets");
            }
            // 否则，假设下一个阶段就是SLOT_PHASE_CORE
            context.setSlotPhase(SLOT_PHASE_CORE);
        }

        boolean vitalsRound = isVitalsCollectionAnswer(context);
        if (vitalsRound) {
            // 如果当前阶段是SLOT_PHASE_VITALS, 则下一个阶段是SLOT_PHASE_CORE
            context.setSlotPhase(SLOT_PHASE_CORE);
        }

        // 计算CORE阶段的case slot是否已经收集完毕
        List<String> corePendingTargets = computePendingTargetsByPhase(state, SLOT_PHASE_CORE);
        if (context.getSlotRoundCount() >= SLOT_MAX_QUESTION_ROUNDS) {
            if (!corePendingTargets.isEmpty()) {
                // 达到最大询问轮次，但是CORE阶段的slot还未收集完成
                return SlotPlanDecision.cancel(
                        normalizeSlotPhase(context.getSlotPhase()),
                        corePendingTargets,
                        "slot_round_limit_core_incomplete",
                        "症状信息仍不完整。请重新开始，并尽量完整描述主诉症状、持续时间、严重程度、年龄和伴随症状。");
            }
            // CORE阶段的slot已经收集完成, 可以继续进入到下一个阶段
            clearCurrentQuestionTargets(state); // 清理本轮要收集的case slot
            return SlotPlanDecision.continueDownstream(context.getSlotPhase(), List.of(), "slot_round_limit_reached");
        }

        // 继续计算下一个阶段所要收集的症状slot
        SlotPlanTargets nextTargets = buildNextQuestionTargets(state, context.getSlotPhase(), missingSlots);
        List<String> questionTargets = nextTargets.questionTargets();
        if (questionTargets.isEmpty()) {
            clearCurrentQuestionTargets(state);
            // 下一个阶段要收集的case slot为空，说明全部收集完毕，可以进入到下一个阶段了
            return SlotPlanDecision.continueDownstream(nextTargets.phase(), questionTargets, "all_slot_targets_handled");
        }

        // 既没有达到重复收集上限，有没有达到最大收集轮次
        if (corePendingTargets.isEmpty()) {
            // CORE阶段的症状已经收集完毕，询问模型是否可以停止收集
            boolean canStop = shouldStopCollectionAfterCoreComplete(state);

            if (canStop) {
                clearCurrentQuestionTargets(state); // 清理本轮要收集的case slot
                // 如果模型认为可以停止收集，则进入下一个阶段
                return SlotPlanDecision.continueDownstream(
                        normalizeSlotPhase(context.getSlotPhase()),
                        questionTargets,
                        "slot_plan_stop_after_core_complete");
            }

        }

        // 更新数据，进入下一次追问
        context.setSlotPhase(nextTargets.phase());
        context.setSlotRoundCount(defaultInt(context.getSlotRoundCount()) + 1);
        context.setSlotCurrentQuestionTargets(new ArrayList<>(questionTargets));
        return SlotPlanDecision.askMore(nextTargets.phase(), questionTargets, "ask_more_slot_targets");
    }

    private SlotPlanTargets buildNextQuestionTargets(ConsultationState state,
                                                     String phase,
                                                     List<String> missingSlots) {
        String planningPhase = phase;
        LinkedHashSet<String> orderedTargets = new LinkedHashSet<>();
        // 本轮要收集的case slot应该首先包含上一轮的missing slot
        for (String target : missingSlots == null ? List.<String>of() : missingSlots) {
            orderedTargets.add(target);
        }

        // 向orderTargets中在添加当前phase中还未收集到的case slot(这里不用担心重复，因为用的是set)
        addPhasePendingTargets(state, planningPhase, orderedTargets);
        // 如果当前阶段还未收集到的症状slot都放入了orderedTargets, 但是orderTargets还是为达到上限
        while (orderedTargets.size() < SLOT_PHASE_BATCH_SIZE) {
            // 计算下一个phase
            String nextPlanningPhase = nextPlanningPhase(planningPhase);
            if (nextPlanningPhase.equals(SLOT_PHASE_END)) {
                break;
            }
            // 添加下一个phase中未收集到的case slot
            addPhasePendingTargets(state, nextPlanningPhase, orderedTargets);
            // 更新当前的阶段
            planningPhase = nextPlanningPhase;
        }
        return new SlotPlanTargets(planningPhase, new ArrayList<>(orderedTargets));
    }

    private void addPhasePendingTargets(ConsultationState state,
                                        String phase,
                                        LinkedHashSet<String> targets) {
        // 遍历当前阶段所有还未收集到有效值的症状slot
        for (String target : computePendingTargetsByPhase(state, phase)) {
            if (targets.size() >= SLOT_PHASE_BATCH_SIZE) {
                // 如果已经达到窗口大小则结束
                return;
            }
            // 添加该症状slot到目标集合
            targets.add(target);
        }
    }

    private String nextPlanningPhase(String phase) {
        String normalized = normalizeSlotPhase(phase);
        if (SLOT_PHASE_VITALS.equals(normalized)) {
            return SLOT_PHASE_CORE;
        }
        if (SLOT_PHASE_CORE.equals(normalized)) {
            return SLOT_PHASE_EXTENDED;
        }
        return SLOT_PHASE_END;
    }

    private List<String> computePendingTargetsByPhase(ConsultationState state, String phase) {
        // 获取指定阶段需要收集的症状slot
        List<String> priority = targetPriorityByPhase(state, phase);

        List<String> missing = new ArrayList<>();
        for (String target : priority) {
            if (!isTargetCompleteInState(state, phase, target)) {
                // 判断state对象中目标slot是否没有值，没有值的slot就是missing slot
                missing.add(target);
            }
        }
        return missing;
    }

    private List<String> targetPriorityByPhase(ConsultationState state, String phase) {
        return switch (phase) {
            case SLOT_PHASE_VITALS -> SLOT_VITALS_TARGET_PRIORITY;
            case SLOT_PHASE_EXTENDED -> SLOT_EXTENDED_TARGET_PRIORITY;
            default -> buildCoreTargetPriority(state);
        };
    }

    private List<String> buildCoreTargetPriority(ConsultationState state) {
        List<String> priority = new ArrayList<>(SLOT_CORE_TARGET_PRIORITY);
        if (!hasSubjectAge(state)) {
            priority.add("age");
        }
        if (!hasSubjectGender(state)) {
            priority.add("gender");
        }
        return priority;
    }

    private boolean isVitalsCollectionAnswer(ConsultationState.CaseContext context) {
        return SLOT_PHASE_VITALS.equals(normalizeSlotPhase(context.getSlotPhase()));
    }

    protected String buildSlotPlanStopInput(ConsultationState state) {
        ConsultationState.Subject subject = state.currentSubject();
        ConsultationState.CaseContext context = state.currentCaseContext();
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("slotPhase", context.getSlotPhase());
        input.put("subject", buildSubjectInput(subject));
        input.put("collectedSlots", buildCollectedSlotInput(context));
        input.put("triageCriteria", TRIAGE_CRITERIA_CN_JSON);
        return toJson(input);
    }

    private Map<String, Object> buildSubjectInput(ConsultationState.Subject subject) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (subject == null) {
            return values;
        }
        putIfNotNull(values, "age", subject.getRealAge());
        putIfNotNull(values, "gender", subject.getGender());
        return values;
    }

    private Map<String, Object> buildCollectedSlotInput(ConsultationState.CaseContext context) {
        Map<String, Object> values = new LinkedHashMap<>();
        putIfNotNull(values, "rawSymptom", context.getRawSymptom());
        putIfNotNull(values, "mainSymptom", context.getMainSymptom());
        putIfNotNull(values, "accompanyingSymptoms", context.getAccompanyingSymptoms());
        putIfNotNull(values, "duration", context.getDuration());
        putIfNotNull(values, "severity", context.getSeverity());
        putIfNotNull(values, "onset", context.getOnset());
        putIfNotNull(values, "provokingFactors", context.getProvokingFactors());
        putIfNotNull(values, "relievingFactors", context.getRelievingFactors());
        putIfNotNull(values, "symptomQuality", context.getSymptomQuality());
        putIfNotNull(values, "symptomLocation", context.getSymptomLocation());
        putIfNotNull(values, "radiation", context.getRadiation());
        putIfNotNull(values, "timeCourse", context.getTimeCourse());
        putIfNotNull(values, "axillaryTemperature", context.getAxillaryTemperature());
        putIfNotNull(values, "spo2", context.getSpo2());
        putIfNotNull(values, "systolicBloodPressure", context.getSystolicBloodPressure());
        putIfNotNull(values, "heartRate", context.getHeartRate());
        putIfNotNull(values, "bloodGlucose", context.getBloodGlucose());
        putIfNotNull(values, "bloodPotassium", context.getBloodPotassium());
        putIfNotNull(values, "negativeDangerSigns", context.getNegativeDangerSigns());
        return values;
    }

    private void putIfNotNull(Map<String, Object> values, String key, Object value) {
        if (value != null) {
            values.put(key, value);
        }
    }

    private record SlotPlanTargets(String phase, List<String> questionTargets) {
    }

    private enum SlotPlanDecisionType {
        ASK_MORE,
        CONTINUE_DOWNSTREAM,
        CANCEL
    }

    private record SlotPlanDecision(SlotPlanDecisionType decision,
                                    String phase,
                                    List<String> pendingTargets,
                                    String reason,
                                    String finalMessage) {

        private static SlotPlanDecision askMore(String phase,
                                                List<String> pendingTargets,
                                                String reason) {
            return new SlotPlanDecision(
                    SlotPlanDecisionType.ASK_MORE,
                    phase,
                    pendingTargets == null ? List.of() : new ArrayList<>(pendingTargets),
                    reason,
                    null);
        }

        private static SlotPlanDecision continueDownstream(String phase,
                                                           List<String> pendingTargets,
                                                           String reason) {
            return new SlotPlanDecision(
                    SlotPlanDecisionType.CONTINUE_DOWNSTREAM,
                    phase,
                    pendingTargets == null ? List.of() : new ArrayList<>(pendingTargets),
                    reason,
                    null);
        }

        private static SlotPlanDecision cancel(String phase,
                                               List<String> pendingTargets,
                                               String reason,
                                               String finalMessage) {
            return new SlotPlanDecision(
                    SlotPlanDecisionType.CANCEL,
                    phase,
                    pendingTargets == null ? List.of() : new ArrayList<>(pendingTargets),
                    reason,
                    finalMessage);
        }
    }

    @Data
    @NoArgsConstructor
    public static class SlotStopOutput {
        @JsonPropertyDescription("Whether slot collection can stop now that mandatory core symptom facts are complete.")
        private Boolean stopCollection;
        @JsonPropertyDescription("Brief clinical reason for the stop or continue decision.")
        private String reason;
    }
}
