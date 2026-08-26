package com.medical.assistant.workflow.node;

import lombok.Data;
import lombok.NoArgsConstructor;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.tool.consultation.EmergencyAssessByVitalsTool;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class EmergencyAssessNode extends AbstractConsultationWorkflowNode {

    private static final Logger log = LoggerFactory.getLogger(EmergencyAssessNode.class);

    private static final String EMERGENCY_SYSTEM_PROMPT = """
            你是医疗问诊流程中的急症评估节点。
            你的任务是基于当前已收集信息做一次性二分类判断：是否存在急症风险。
            """.stripIndent();

    private static final String EMERGENCY_INSTRUCTION = """
            判断原则：
            - 采取保守策略：只要疑似急症，或无法安全排除急症，就判定 emergency=true。
            - 不允许追问，不允许返回 UNKNOWN。
            - triageLevel 只能是 EMERGENCY 或 NON_EMERGENCY。
            - finalTriageLevel 必须只使用 1、2、3、4、5，其中数字越小越紧急，4，5 才是非急症。
            - 本节点只负责判断是否需要立即终止问诊并提示前往急诊；只有 1级急危、2级急重、3级急症需要返回 emergency=true 且 triageLevel="EMERGENCY"。
            - 4级亚急症不触发立即急诊终止；finalTriageLevel 为 4 或 5 时，必须返回 emergency=false 且 triageLevel="NON_EMERGENCY"。
            - 不要输出“中度关注”“优先门诊”“专科评估”这类不属于本系统的分级。

            工具调用规则：
            - 如果输入中 heartRate、systolicBloodPressure、spo2、axillaryTemperature 至少一个有值，必须调用 `emergency_assess_by_vitals_tool`。
            - 如果上述四项都没有值，不要调用工具，objectiveTriageLevel、objectiveDataSummary、objectiveTriageReason 返回 null 或空字符串。
            - 工具只用于客观生命体征评级；不要自行估算、改写或编造工具结果。
            - 心率、收缩压、SpO2、腋温相关客观评级必须以工具结果为准，不能由模型自行按阈值判断。
            - 工具返回后，objectiveTriageLevel 必须等于工具返回 triageLevel。
            - objectiveDataSummary 必须复述工具返回 objectiveDataSummary，表示每个用到的客观数据。
            - objectiveTriageReason 必须复述工具返回 reason。
            - 工具返回 5 级只说明当前客观生命体征未命中 1-3 级指标，不代表整体一定非急症。

            人工标准评估规则：
            - manualTriageLevel 只能基于用户症状、主诉、伴随症状、严重程度、危险信号、年龄、发病情况、部位、既往病等信息判断。
            - manualTriageReason 必须说明命中的人工评定指标或为什么未命中高危人工指标。
            - finalTriageLevel 使用 objectiveTriageLevel 与 manualTriageLevel 中更紧急的等级；如果只有一个等级可用，则使用可用等级。
            - 患者级别以其中任一最高级别指标确定；1mmHg=0.133kPa。

            急诊分诊标准：
            1级 急危：正在或即将发生生命威胁或病情恶化，需要立即积极干预。
            人工评定指标：心搏/呼吸停止或节律不稳定；气道不能维持；休克；明确心肌梗死；急性意识障碍/无反应或仅有疼痛刺激反应（GCS < 9）；癫痫持续状态；复合伤（需要快速团队应对）；急性药物过量；严重精神行为异常，正在自伤或他伤且需立即药物控制；严重休克的儿童/婴儿；小儿惊厥等。

            2级 急重：病情危重或迅速恶化，短时间内不治疗可危及生命或造成严重器官功能衰竭；或短时间治疗可对预后产生重大影响，如溶栓、解毒等。
            人工评定指标：气道风险，严重呼吸困难/气道不能保护；循环障碍，皮肤湿冷花斑，灌注差/怀疑脓毒症；昏睡（强烈刺激下有防御反应）；急性脑卒中；类似心脏因素的胸痛；不明原因严重疼痛伴大汗（脐以上）；胸腹疼痛且已有证据表明或高度怀疑急性心梗、急性肺栓塞、主动脉夹层、主动脉瘤、急性心肌炎/心包炎、心包积液、异位妊娠、消化道穿孔、睾丸扭转；所有原因所致严重疼痛（7~10分）；活动性或严重失血；严重局部创伤-大的骨折、截肢；过量接触或摄入药物、毒物、化学物质、放射物质等；严重精神行为异常（暴力或攻击），直接威胁自身或他人，需要被约束。

            3级 急症：存在潜在生命威胁，短时间不干预可进展至威胁生命或产生不利结局。
            人工评定指标：有急性起病或明确急性加重证据的哮喘且血压、脉搏稳定，不能仅凭呼吸困难或喘息命中此项；嗜睡（可唤醒，无刺激情况下转入睡眠）；间断癫痫发作；中等程度非心源性胸痛；中等程度或年龄 > 65岁无高危因素的腹痛；任何原因出现中重度疼痛，需要止疼（4~6分）；任何原因导致中度失血；头外伤；中等程度外伤，肢体感觉运动异常；持续呕吐/脱水；精神行为异常：有自残风险/急性精神错乱或思维混乱/焦虑/抑郁/潜在攻击性；稳定的新生儿。

            4级 非急症：存在潜在严重性，一定时间内未治疗可能恶化或出现不利结局；症状可能加重或持续时间延长。
            客观评估指标：生命体征平稳。
            人工评定指标：吸入异物，无呼吸困难；吞咽困难，无呼吸困难；呕吐或腹泻，无脱水；中等程度疼痛，有一些危险特征；无肋骨疼痛或呼吸困难的胸部损伤；非特异性轻度腹痛；轻微出血；轻微头部损伤，无意识丧失；小的肢体创伤，生命体征正常，轻中度疼痛；关节热胀，轻度肿痛；精神行为异常，但对自身或他人无直接威胁。

            5级 非急症：慢性或非常轻微症状，即便等待一段时间治疗也不会对结局产生大的影响。
            客观评估指标：生命体征平稳。
            人工评定指标：病情稳定，症状轻微；低危病史且目前无症状或症状轻微；无危险特征的微疼痛；微小伤口-不需要缝合的小擦伤、裂伤；熟悉的慢性症状患者；轻微精神行为异常；稳定恢复期或无症状复诊/仅开药；仅开具医疗证明。

            返回匹配 schema 的结构化结果。
            """.stripIndent();

    private ReactAgent emergencyAssessAgent;
    @Autowired
    private EmergencyAssessByVitalsTool emergencyAssessByVitalsTool;

    @Override
    protected String nodeId() {
        return NODE_EMERGENCY_ASSESS;
    }

    @PostConstruct
    void init() {
        initializeCommonAgents();
        this.emergencyAssessAgent = createAgent(
                "consult_emergency_assess_agent",
                EMERGENCY_SYSTEM_PROMPT,
                EMERGENCY_INSTRUCTION,
                "emergency_decision",
                EmergencyOutput.class,
                emergencyAssessByVitalsTool);
    }


    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        ConsultationState state = readSessionState(overallState);

        // 基于模型完成急症评估，同时提供客观体征数据评估的工具给模型
        // TODO assessEmergency(state);
        EmergencyOutput emergency = null;
        boolean immediateEmergency = emergency.finalTriageLevel <= 3;
        // 在CaseContext对象中设置急症评估结果
        state.currentCaseContext().setEmergency(immediateEmergency);
        // case表急症评估的结果
        if (immediateEmergency) {
            // 如果是急症，则直接终止分诊流程
            String message = "已识别到急症风险，请立即前往急诊就医。";
            state.currentCaseContext().setFinalAnswer(message);
            // 更新case表中的数据
            // TODO finishActiveCaseWithFinalAnswer(state, OUTCOME_FINALIZE);
            return terminalOutput(state, OUTCOME_FINALIZE, message, Map.of());
        }
        return output(state, OUTCOME_CONTINUE, null, Map.of());
    }

    public EmergencyOutput assessEmergency(ConsultationState state) {
        // 构造模型的输入
        // TODO buildStateSummaryInput(state);
        String input = null;
        EmergencyOutput output = callStructuredAgent(
                emergencyAssessAgent,
                input,
                state,
                "emergency_assess", EmergencyOutput.class);
        // 简单验证模型的回复是否是自相矛盾的
        // TODO validateEmergencyOutput(output);

        return output;
    }


    // 简单校验模型的回复是否是自相矛盾
    private void validateEmergencyOutput(EmergencyOutput output) {
        if (output == null) {
            throw new IllegalStateException("emergency_assess returned empty output.");
        }
        if (output.getFinalTriageLevel() == null) {
            throw new IllegalStateException("emergency_assess missing finalTriageLevel.");
        }
        if (output.getFinalDecisionReason() == null || output.getFinalDecisionReason().isBlank()) {
            throw new IllegalStateException("emergency_assess missing finalDecisionReason.");
        }
        if (output.getObjectiveTriageLevel() == null && output.getManualTriageLevel() == null) {
            throw new IllegalStateException("emergency_assess missing both objectiveTriageLevel and manualTriageLevel.");
        }
        int finalLevel = output.getFinalTriageLevel();
        int minLevel = output.getManualTriageLevel();
        if (output.getObjectiveTriageLevel() != null) {
            minLevel = Math.min(output.manualTriageLevel, output.getObjectiveTriageLevel());
        }

        if (minLevel != finalLevel) {
            throw new IllegalStateException("emergency_assess inconsistent non-emergency finalTriageLevel.");
        }
    }


    private String buildStateSummaryInput(ConsultationState state) {
        return
                "TOOL_CALL_REMINDER: 如果 heartRate、systolicBloodPressure、spo2、axillaryTemperature 至少一个有值，必须先调用 emergency_assess_by_vitals_tool。\n"
                + "FINAL_LEVEL_RULE: finalTriageLevel 取 objectiveTriageLevel 与 manualTriageLevel 中数字更小的等级。\n"
                + "IMMEDIATE_EMERGENCY_RULE: 只有 finalTriageLevel 为 1、2、3 时 emergency=true；finalTriageLevel 为 4 或 5 时 emergency=false。\n"
                + "mainSymptom: " + state.currentCaseContext().getMainSymptom() + "\n"
                + "accompanyingSymptoms: " + state.currentCaseContext().getAccompanyingSymptoms() + "\n"
                + "normalizedSymptoms: " + state.currentCaseContext().getNormalizedConfirmedSymptoms() + "\n"
                + "age: " + state.currentSubject().getRealAge() + "\n"
                + "duration: " + defaultText(state.currentCaseContext().getDuration()) + "\n"
                + "severity: " + defaultText(state.currentCaseContext().getSeverity()) + "\n"
                + "onset: " + defaultText(state.currentCaseContext().getOnset()) + "\n"
                + "provokingFactors: " + state.currentCaseContext().getProvokingFactors() + "\n"
                + "relievingFactors: " + state.currentCaseContext().getRelievingFactors() + "\n"
                + "symptomQuality: " + defaultText(state.currentCaseContext().getSymptomQuality()) + "\n"
                + "symptomLocation: " + defaultText(state.currentCaseContext().getSymptomLocation()) + "\n"
                + "timeCourse: " + defaultText(state.currentCaseContext().getTimeCourse()) + "\n"
                + "negativeDangerSigns: " + state.currentCaseContext().getNegativeDangerSigns() + "\n"
                + "axillaryTemperature: " + state.currentCaseContext().getAxillaryTemperature() + "\n"
                + "spo2: " + state.currentCaseContext().getSpo2() + "\n"
                + "systolicBloodPressure: " + state.currentCaseContext().getSystolicBloodPressure() + "\n"
                + "heartRate: " + state.currentCaseContext().getHeartRate();
    }

    @Data
    @NoArgsConstructor
    public static class EmergencyOutput {
        @JsonPropertyDescription("Objective triage level returned by emergency_assess_by_vitals_tool. Use 1-5, or null when no heart rate, systolic blood pressure, SpO2, or axillary temperature was provided.")
        private Integer objectiveTriageLevel;
        @JsonPropertyDescription("Final explanation for the emergency decision and final triage level.")
        private String finalDecisionReason;
        @JsonPropertyDescription("A single string listing every objective data item used by the vitals tool, such as 心率=120；收缩压=180. Empty when no objective data was provided.")
        private String objectiveDataSummary;
        @JsonPropertyDescription("Reason returned by the vitals tool, or empty when the tool was not called.")
        private String objectiveTriageReason;
        @JsonPropertyDescription("Triage level judged from symptoms and manual triage criteria. Use 1-5, where 5 means non-emergency.")
        private Integer manualTriageLevel;
        @JsonPropertyDescription("Reason for the manual triage level, including the matched manual criterion or why high-risk criteria were not matched.")
        private String manualTriageReason;
        @JsonPropertyDescription("Final triage level after combining objective and manual results. Use 1-5.")
        private Integer finalTriageLevel;

    }

}
