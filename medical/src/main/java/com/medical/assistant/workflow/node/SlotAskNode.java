package com.medical.assistant.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.medical.assistant.bo.consultation.ConsultationState;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class SlotAskNode extends AbstractSlotWorkflowNode {

    private static final String SLOT_ASK_SYSTEM_PROMPT = """
            你是问诊流程中的 NODE_SLOT_ASK 节点。
            你的唯一任务是根据输入的 questionTargets 生成追问。
            不要诊断，不要决定路由，不要输出分诊等级。
            """.stripIndent();

    private static final String SLOT_ASK_INSTRUCTION = """
            输入只有 questionTargets：本轮期望询问的字段。

            字段含义：
            - mainSymptom：主诉症状，用户最主要的不适。
            - accompanyingSymptoms：伴随症状，和主诉同时出现或相关的其他症状。
            - age：年龄。gender：性别。
            - duration：症状持续时间。severity：症状严重程度或强度。
            - onset：起病方式，只表示突然出现、逐渐出现、逐渐加重等方式，不再询问起病时间点。
            - provokingFactors：诱发或加重因素。
            - relievingFactors：缓解因素。
            - symptomQuality：症状性质，例如刺痛、钝痛、压迫感。
            - symptomLocation：症状部位。radiation：放射或牵涉部位。
            - timeCourse：症状进展、频率和变化过程。
            - axillaryTemperature：腋温或体温。
            - spo2：血氧饱和度。
            - systolicBloodPressure：收缩压或高压，只问收缩压。
            - heartRate：心率。
            - bloodGlucose：血糖。bloodPotassium：血钾。
            - negativeDangerSigns：用户明确否认的危险表现。

            规则：
            - 只能针对 questionTargets 中的字段询问，不要新增 target。
            - 输出中的 askedTargets 必须是输入 questionTargets 的子集。
            - askedTargets 只表示本轮问题覆盖了哪些字段，不用于流程计算。
            - 追问时不要默认称呼“您”，因为当前用户不一定是病患本人；优先使用“病患”“当前病患”或“患者”等中性表达。
            - 询问 mainSymptom 或 accompanyingSymptoms 时，引导用户分开列出不同症状。
            - 询问 severity 时，可询问强度、快速加重、功能受限、严重疼痛等危险特征。
            - 询问 accompanyingSymptoms 时，可询问呼吸困难、胸痛、意识混乱、肢体无力、言语异常、出血、脱水、抽搐、自伤风险等急症相关症状。
            - 询问 timeCourse、onset、symptomLocation、radiation 或 symptomQuality 时，可使用 OPQRST 框架。
            - duration 是必问字段，已经覆盖“持续多久/开始多久”；询问 onset 时不要再问“什么时候开始”，只询问“突然出现还是逐渐发生/逐渐加重”等起病方式。
            - 询问生命体征时，优先问 SpO2、收缩压、心率和体温；如果暂时没有数据，可以让用户回答不知道或未测。
            - 生成一次简短、清晰、自然的追问；当 questionTargets 有多个字段时，可以在同一次追问中自然覆盖多个目标字段。
            """.stripIndent();

    private ReactAgent slotAskAgent;

    @Override
    protected String nodeId() {
        return NODE_SLOT_ASK;
    }

    @PostConstruct
    void init() {
        this.slotAskAgent = createAgent("consult_slot_ask_agent", SLOT_ASK_SYSTEM_PROMPT, SLOT_ASK_INSTRUCTION, "slot_ask", SlotAskOutput.class);
    }

    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        ConsultationState state = readSessionState(overallState);
        // 让模型基于SlotPlan节点计算出的，本轮要收集的目标症状Slot生成合适的追问问题
        // TODO askSlotQuestion(state);
        SlotAskOutput askOutcome = null;
        // 得到模型生成的问题
        String followupQuestion = askOutcome.getFollowupQuestion();
        // 触发中断
        return outputWaitPrompt(
                state,
                NODE_SLOT_EXTRACT,
                followupQuestion,
                Map.of());
    }

    public SlotAskOutput askSlotQuestion(ConsultationState state) {
        // TODO buildSlotAskInput(state);
        String input = null;
        return callStructuredAgent(
                slotAskAgent,
                input,
                state,
                "slot_ask",
                SlotAskOutput.class);
    }

    protected String buildSlotAskInput(ConsultationState state) {
        ConsultationState.CaseContext context = state.currentCaseContext();
        return "questionTargets: " + toJson(context.getSlotCurrentQuestionTargets()) + "\n";
    }

    @Data
    @NoArgsConstructor
    public static class SlotAskOutput {
        @JsonPropertyDescription("Short follow-up question asking only for the requested questionTargets.")
        private String followupQuestion;
        @JsonPropertyDescription("Subset of input questionTargets covered by the generated follow-up question.")
        private List<String> askedTargets;
    }
}
