package com.medical.assistant.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.medical.assistant.bo.consultation.ConsultationState;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ComposeAnswerNode extends AbstractConsultationWorkflowNode {

    private static final String COMPOSE_ANSWER_SYSTEM_PROMPT = """
            你是医疗分诊工作流中的最终回复节点。
            """.stripIndent();

    private static final String COMPOSE_ANSWER_INSTRUCTION = """
            只使用输入中的 normalizedSymptoms 和 department 来提供建议就诊科室。
            department 是候选科室列表，默认保留并输出候选科室。
            只有当你能根据 normalizedSymptoms 明确判断某个候选科室与当前症状低相关时，才忽略该科室。
            对于无法明确判断是否低相关的候选科室，继续保留。
            不要提及、比较或解释被忽略的低相关科室。
            不要输出疾病诊断、用药建议、治疗方案。
            如果 department 为空或信息不足，建议线下就医或咨询导诊台。
            在生成回复后的最后追加标准免责声明。
            返回符合已配置 schema 的结构化输出。
            """.stripIndent();

    private ReactAgent composeAnswerAgent;

    @Override
    protected String nodeId() {
        return NODE_COMPOSE_ANSWER;
    }

    @PostConstruct
    void init() {
        initializeCommonAgents();
        this.composeAnswerAgent = createAgent(
                "consult_compose_answer_agent",
                COMPOSE_ANSWER_SYSTEM_PROMPT,
                COMPOSE_ANSWER_INSTRUCTION,
                "compose_answer",
                ComposeAnswerOutput.class);
    }

    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        ConsultationState state = readSessionState(overallState);
        // 调用模型，让模型根据归一化症状和RetrievelEvidenceNode得到的建议科室集合，生成合适的回复
        // TODO composeAnswer(state);
        String finalAnswer = null;
        // 设置最终回复
        state.currentCaseContext().setFinalAnswer(finalAnswer);
        // 更新数据库和病例知识库
        finishActiveCaseWithFinalAnswer(state, OUTCOME_FINALIZE);
        return terminalOutput(state, OUTCOME_FINALIZE, finalAnswer, Map.of());
    }

    public String composeAnswer(ConsultationState state) {
        // TODO buildComposeInput(state);
        String input = null;
        ComposeAnswerOutput output = callStructuredAgent(
                composeAnswerAgent,
                input,
                state,
                "compose_answer",
                ComposeAnswerOutput.class);
        String answer = output.getAnswer();
        if (answer.isBlank()) {
            throw new IllegalStateException("compose_answer returned empty answer.");
        }

        return answer;
    }

    private String buildComposeInput(ConsultationState state) {
        return "normalizedSymptoms: " + state.currentCaseContext().getNormalizedConfirmedSymptoms() + "\n"
                + "department: " + state.currentCaseContext().getAdviceDepartments() + "\n";
    }

    @Data
    @NoArgsConstructor
    public static class ComposeAnswerOutput {
        @JsonPropertyDescription("最终回复")
        private String answer;
    }
}
