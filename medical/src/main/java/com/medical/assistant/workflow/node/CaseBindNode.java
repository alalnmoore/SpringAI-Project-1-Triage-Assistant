package com.medical.assistant.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.entity.ConsultationCaseDO;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class CaseBindNode extends AbstractConsultationWorkflowNode {

    private static final String CASE_BIND_SYSTEM_PROMPT = """
            你是医疗分诊流程中的病例绑定节点。
            你的任务是判断当前输入是否包含足够的症状或病情信息，可以用于创建一次分诊病例。
            不要做诊断，不要分诊到科室，也不要选择历史病例。
            """.stripIndent();

    private static final String CASE_BIND_INSTRUCTION = """
            请返回符合配置 schema 的结构化结果。

            判断规则：
            - 只基于 userMessage 判断是否可以创建病例。
            - 如果 userMessage 描述了症状或病情，isSymptomDescription 返回 true，并将可作为病例种子的症状或病情事实写入 caseSymptomDescription。
            - caseSymptomDescription 只保留症状或病情事实，不要只包含患者身份信息。
            - 如果 userMessage 不足以创建病例，isSymptomDescription 返回 false，caseSymptomDescription 留空，并在 followupQuestion 中请用户描述当前症状或病情。
            """.stripIndent();

    private ReactAgent caseBindAgent;

    @Override
    protected String nodeId() {
        return NODE_CASE_BIND;
    }

    @PostConstruct
    void init() {
        initializeCommonAgents();
        this.caseBindAgent = createAgent(
                "consult_case_bind_agent",
                CASE_BIND_SYSTEM_PROMPT,
                CASE_BIND_INSTRUCTION,
                "case_bind_decision",
                CaseBindOutput.class);
    }

    @Override
    public Map<String, Object> apply(OverAllState overallState) {
        // 读取OverAllState中的ConsultationState
        // TODO readSessionState(overallState);
        ConsultationState state = null;
        // 判断是否是中断恢复，并判断用户是否输入了重开，或者取消意图
        // TODO resumedControlOutputIfNeeded(overallState, state);
        Map<String, Object> controlOutput = null;
        if (controlOutput != null) {
            return controlOutput;
        }
        // 基于模型判断用户是否输入了有效的case 症状
        // TODO bindCase(state, readUserMessage(overallState));
        CaseBindOutput outcome = null;
        // 获取CaseBind节点抽取出的症状信息
        String caseSymptomDescription = trimToNull(outcome.getCaseSymptomDescription());
        if (!outcome.getIsSymptomDescription() || isBlank(caseSymptomDescription)) {
            // 如果没有抽取到合适的症状信息，则触发中断追问
            // TODO return handleCaseBindRetry(state, outcome, Map.of());
            return null;
        }
        // 针对当前的病患创建新的case
        // TODO applyNewCase(state, caseSymptomDescription);
        return output(state, OUTCOME_CONTINUE, null, Map.of());
    }

    protected Map<String, Object> handleCaseBindRetry(ConsultationState state,
                                                      CaseBindOutput outcome,
                                                      Map<String, Object> extra) {
        // 得到下次追问的问题
        String question = ensureQuestion(outcome.getFollowupQuestion(), "请直接描述当前症状或病情。");
        // 获取重试次数
        int nextCount = incrementCaseBindRetry(state);
        if (nextCount < CASE_BIND_NON_SYMPTOM_LIMIT) {
            // 跳转到NODE_WAIT_CASE_INPUT
            return outputWaitPrompt(state, NODE_CASE_BIND, question, extra);
        }

        String message = "当前输入无法作为有效症状描述。如仍需帮助，请线下就医或咨询导诊台。";

        // 超过最大重试次数结束
        return terminalOutput(state, OUTCOME_CANCEL, message, extra);
    }

    protected int incrementCaseBindRetry(ConsultationState state) {
        ConsultationState.Subject subject = state.currentSubject();
        int nextCount = defaultInt(subject.getCaseBindRetryCount()) + 1;
        subject.setCaseBindRetryCount(nextCount);
        return nextCount;
    }


    protected void applyNewCase(ConsultationState state, String rawSymptom) {
        Long subjectId = state.getActiveSubjectId();
        // 在数据库中保存case信息
        // TODO consultationCaseStore.create(state.getConversationId(), subjectId, rawSymptom);
        ConsultationCaseDO row = null;

        Long caseId = row.getId();
        state.setActiveCaseId(caseId);
        // 创建CaseContext对象存储分诊过程中的病例数据
        ConsultationState.CaseContext caseContext = state.currentCaseContext();
        caseContext.setSubjectId(subjectId);
        caseContext.setCaseId(caseId);
        caseContext.setRawSymptom(rawSymptom);
        // 清理之前在SubjectResolveNode中收集的性别，年龄，症状, 以及casebind重试次数
        // TODO clearState(state);
        // 更新conversation表中的activeCaseId
        // TODO consultationStateStore.updateActiveCase(state);
    }

    protected void clearState(ConsultationState state) {
        state.setPendingCaseSeedMessage(null);
        state.setPendingSubjectAgeText(null);
        state.setPendingSubjectGender(null);
        state.currentSubject().setCaseBindRetryCount(0);
    }

    public CaseBindOutput bindCase(ConsultationState state, String userMessage) {
        // TODO buildCaseBindInput(userMessage);
        String input = null;
        return callStructuredAgent(
                caseBindAgent,
                input,
                state,
                "case_bind",
                CaseBindOutput.class);
    }

    private String buildCaseBindInput(String userMessage) {
        return "userMessage: " + defaultText(userMessage) + "\n";
    }

    @Data
    @NoArgsConstructor
    public static class CaseBindOutput {
        @JsonPropertyDescription("Whether the current input contains enough symptom or illness facts to create a consultation case.")
        private Boolean isSymptomDescription;
        @JsonPropertyDescription("Symptom or illness facts to use as the case seed. Do not include only subject identity details.")
        private String caseSymptomDescription;
        @JsonPropertyDescription("Question to ask when symptom information is insufficient; empty when no follow-up is needed.")
        private String followupQuestion;
        @JsonPropertyDescription("Brief reason for the case binding decision.")
        private String reason;
    }
}
