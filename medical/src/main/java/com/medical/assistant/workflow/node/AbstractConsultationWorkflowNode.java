package com.medical.assistant.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.agent.Builder;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.exception.EmptyStructuredResponseException;
import com.medical.assistant.bo.consultation.TriageControlOutcome;
import com.medical.assistant.store.consultation.ConsultationCaseStore;
import com.medical.assistant.store.consultation.ConsultationStateStore;
import com.medical.assistant.store.consultation.ConsultationSubjectStore;
import com.medical.assistant.store.kg.KgStore;
import com.medical.assistant.util.SymptomNormalizationCache;
import com.medical.assistant.bo.consultation.DiseaseEvidenceResult;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.template.TemplateRenderer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

abstract class AbstractConsultationWorkflowNode implements NodeAction {

    private static final String TRIAGE_CONTROL_SYSTEM_PROMPT = """
            你是正在进行中的医疗分诊流程控制节点。
            你的任务是判断用户是否明确终止当前分诊。
            """.stripIndent();

    private static final String TRIAGE_CONTROL_INSTRUCTION = """

            动作定义：
            - CONTINUE：用户在回答当前分诊问题、补充症状、继续当前流程，或者意图不明确。
            - CANCEL：用户明确要结束、取消或停止当前分诊。

            严格规则：
            - 不要做关键词匹配，必须结合整体语义判断。
            - 类似“没有”“不是”“不清楚”“不知道”、数字或症状细节，必须判为 CONTINUE。
            - 只要没有明确要求重开或切换分诊，提到其他对象或其他症状也仍然判为 CONTINUE。
            - 只有明确的控制意图才能判为 CANCEL。

            返回结构必须匹配配置的 schema。
            """.stripIndent();

    protected static final String KEY_SESSION_STATE = "consultation_session_state";
    protected static final String KEY_USER_MESSAGE = "userMessage";
    protected static final String KEY_FLOW_OUTCOME = "flow_outcome";
    protected static final String KEY_RESPONSE_MESSAGE = "response_message";
    protected static final String KEY_HUMAN_RESUME = "human_resume";
    protected static final String KEY_WAIT_PROMPT = "wait_prompt";
    protected static final String KEY_WAIT_STAGE = "wait_stage";

    protected static final String OUTCOME_CONTINUE = "CONTINUE";
    protected static final String OUTCOME_FOLLOWUP = "FOLLOWUP";
    protected static final String OUTCOME_FINALIZE = "FINALIZE";
    protected static final String OUTCOME_CANCEL = "CANCEL";
    protected static final String OUTCOME_RESTART = "RESTART";

    protected static final int MAX_WAIT_RETRIES = 3;
    protected static final int CASE_BIND_NON_SYMPTOM_LIMIT = 3;
    protected static final int SUBJECT_RESOLVE_MAX_RETRIES = MAX_WAIT_RETRIES;

    protected static final String NODE_SUBJECT_RESOLVE = "subject_resolve";
    protected static final String NODE_CASE_BIND = "case_bind";
    protected static final String NODE_SLOT_EXTRACT = "slot_extract";
    protected static final String NODE_SLOT_PLAN = "slot_plan";
    protected static final String NODE_SLOT_ASK = "slot_ask";
    protected static final String NODE_SYMPTOM_ALIGN_PREPARE = "symptom_align_prepare";
    protected static final String NODE_SYMPTOM_ALIGN_ASK = "symptom_align_ask";
    protected static final String NODE_SYMPTOM_ALIGN_SELECT = "symptom_align_select";
    protected static final String NODE_EMERGENCY_ASSESS = "emergency_assess";
    protected static final String NODE_RETRIEVE_EVIDENCE = "retrieve_evidence";
    protected static final String NODE_COMPOSE_ANSWER = "compose_answer";

    protected static final String SLOT_PHASE_RAW = "RAW";
    protected static final TemplateRenderer RAW_TEMPLATE_RENDERER = (template, variables) -> template;

    @Autowired(required = false)
    protected KgStore kgStore;
    @Autowired(required = false)
    protected SymptomNormalizationCache symptomNormalizationCache;
    @Autowired(required = false)
    protected ConsultationStateStore consultationStateStore;
    @Autowired(required = false)
    protected ConsultationSubjectStore consultationSubjectStore;
    @Autowired(required = false)
    protected ConsultationCaseStore consultationCaseStore;
    @Autowired(required = false)
    private ChatModel chatModel;
    @Autowired(required = false)
    protected ObjectMapper objectMapper;
    private ReactAgent triageControlAgent;

    protected void initializeCommonAgents() {
        this.triageControlAgent = createAgent(
                "consult_triage_control_agent",
                TRIAGE_CONTROL_SYSTEM_PROMPT,
                TRIAGE_CONTROL_INSTRUCTION,
                "triage_control",
                TriageControlOutput.class);
    }

    protected abstract String nodeId();

    protected TriageControlOutput judgeTriageControl(ConsultationState state,
                                                      String userMessage,
                                                      String lastQuestion) {
        return callStructuredAgent(
                triageControlAgent,
                buildTriageControlInput(state, userMessage, lastQuestion),
                state,
                "triage_control",
                TriageControlOutput.class);
    }

    protected Map<String, Object> resumedControlOutputIfNeeded(OverAllState overallState,
                                                               ConsultationState state) {
        // 读取resume标志判断是否是中断恢复
        if (!read(overallState, KEY_HUMAN_RESUME, Boolean.class, false)) {
            return null;
        }
        // 如果是中断恢复则马上将标志位置为false
        overallState.updateState(Map.of(KEY_HUMAN_RESUME, false));

        // 基于模型判断用户是否有CANCEL的意图
        TriageControlOutput decision = judgeTriageControl(
                state,
                // 读取用户消息
                readUserMessage(overallState),
                // 读取用户生成的问题
                read(overallState, KEY_WAIT_PROMPT, String.class, null));
        String action = decision.getAction();
        if ("CANCEL".equals(action)) {
            String message = trimToNull(decision.getReply());
            // 更新数据库表consultation_case中的case状态
            markActiveCaseTerminal(state, OUTCOME_CANCEL, message == null ? "本次分诊已结束。" : message);
            // 清理conversation表中的会话数据
            finishTriage(state);
            return output(state, OUTCOME_CANCEL, message, Map.of());
        }
        return null;
    }


    protected Map<String, Object> outputWaitPrompt(ConsultationState state,
                                                   String resumeNode,
                                                   String question,
                                                   Map<String, Object> extra) {

        Map<String, Object> map = output(state, OUTCOME_FOLLOWUP, question, extra);
        map.put(KEY_WAIT_PROMPT, question);
        map.put(KEY_WAIT_STAGE, resumeNode);
        return map;
    }


    protected ConsultationState readSessionState(OverAllState overallState) {
        return read(overallState, KEY_SESSION_STATE, ConsultationState.class, new ConsultationState());
    }

    protected String readUserMessage(OverAllState overallState) {
        return read(overallState, KEY_USER_MESSAGE, String.class, "");
    }

    protected Map<String, Object> output(ConsultationState state,
                                         String outcome,
                                         String message,
                                         Map<String, Object> extra) {
        Map<String, Object> map = new HashMap<>();
        map.put(KEY_FLOW_OUTCOME, outcome);
        map.put(KEY_RESPONSE_MESSAGE, message);
        map.putAll(extra);
        return map;
    }

    protected Map<String, Object> terminalOutput(ConsultationState state,
                                                 String outcome,
                                                 String message, Map<String, Object> extra) {

        // 更新conversation表
        finishTriage(state);
        return output(state, outcome, message, extra);
    }


    protected void finishActiveCaseWithFinalAnswer(ConsultationState state, String outcome) {
        ConsultationState.CaseContext context = state.currentCaseContextOrNull();
        consultationCaseStore.finishWithFinalAnswer(
                state,
                nodeId(),
                outcome,
                context.getFinalAnswer());
    }


    protected void markActiveCaseTerminal(ConsultationState state, String outcome, String finalMessage) {
        if (isBlank(state.getActiveSubjectId()) || isBlank(state.getActiveCaseId())) {
            return;
        }
        consultationCaseStore.markTerminal(state.getActiveCaseId(), nodeId(), outcome, finalMessage);
    }

    protected Map<String, Object> cancelActiveCaseWithMessage(ConsultationState state,
                                                              String message,
                                                              Map<String, Object> extra) {
        ConsultationState.CaseContext context = state.currentCaseContextOrNull();
        context.setFinalAnswer(message);
        // 更新case表
        markActiveCaseTerminal(state, OUTCOME_CANCEL, message);
        return terminalOutput(state, OUTCOME_CANCEL, message, extra);
    }

    protected void finishTriage(ConsultationState state) {
        if (state == null) {
            return;
        }
        consultationStateStore.finishTriage(state);

    }

    protected List<DiseaseEvidenceResult> emptyEvidence() {
        return List.of();
    }


    protected <T> T read(OverAllState overallState, String key, Class<T> clazz, T defaultValue) {
        return overallState.value(key, clazz).orElse(defaultValue);
    }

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

    protected int defaultInt(Integer value) {
        return value == null ? 0 : value;
    }

    protected String ensureQuestion(String question, String fallback) {
        if (question == null || question.isBlank()) {
            return fallback;
        }
        return question;
    }

    protected boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    protected boolean isBlank(Long value) {
        return value == null;
    }

    protected boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    protected String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    protected Map<String, Object> singleExtra(String key, Object value) {
        Map<String, Object> extra = new HashMap<>();
        extra.put(key, value);
        return extra;
    }

    protected ReactAgent createAgent(String name,
                                     String systemPrompt,
                                     String instruction,
                                     String outputKey,
                                     Class<?> outputType,
                                     Object... methodToolsTargets) {
        Builder builder = ReactAgent.builder()
                .name(name)
                .model(chatModel)
                .systemPrompt(systemPrompt)
                .instruction(instruction)
                .templateRenderer(RAW_TEMPLATE_RENDERER);
        if (methodToolsTargets != null && methodToolsTargets.length > 0) {
            builder.methodTools(methodToolsTargets);
        }
        if (outputType != null) {
            builder.outputType(outputType);
        }
        return builder.build();
    }

    protected ReactAgent createAgent(String name,
                                     String systemPrompt,
                                     String instruction,
                                     String outputKey,
                                     Object... methodToolsTargets) {
        return createAgent(name, systemPrompt, instruction, outputKey, null, methodToolsTargets);
    }


    protected AssistantMessage callAgent(ReactAgent agent, String input, ConsultationState state, String nodeName) {
        RunnableConfig config = buildAgentConfig(state, nodeName, agent.name());
        try {
            return agent.call(input, config);
        } catch (Exception ex) {
            throw new IllegalStateException(nodeName + " failed to execute LLM agent.", ex);
        }
    }


    protected <T> T callStructuredAgent(ReactAgent agent,
                                        String input,
                                        ConsultationState state,
                                        String nodeName,
                                        Class<T> outputType) {
        AssistantMessage message = callAgent(agent, input, state, nodeName);
        if (message == null || message.getText() == null || message.getText().isBlank()) {
            throw new EmptyStructuredResponseException(nodeName);
        }
        try {
            BeanOutputConverter<T> converter = new BeanOutputConverter<>(outputType);
            return converter.convert(message.getText());
        } catch (Exception ex) {
            throw new IllegalStateException(nodeName + " failed to parse structured LLM response.", ex);
        }
    }


    protected RunnableConfig buildAgentConfig(ConsultationState state, String stage, String agentName) {
        RunnableConfig.Builder builder = RunnableConfig.builder();
        String conversationId = idText(state.getConversationId());
        String agentThreadId = agentThreadId(agentName, conversationId);
        if (agentThreadId != null && !agentThreadId.isBlank()) {
            builder.threadId(agentThreadId);
        }
        addMetadata(builder, "conversationId", conversationId);
        addMetadata(builder, "stage", stage);
        RunnableConfig config = builder.build();
        if (conversationId != null && !conversationId.isBlank()) {
            config.context().put("conversationId", conversationId);
        }
        if (stage != null && !stage.isBlank()) {
            config.context().put("stage", stage);
        }
        return config;
    }

    private void addMetadata(RunnableConfig.Builder builder, String key, String value) {
        if (value != null && !value.isBlank()) {
            builder.addMetadata(key, value);
        }
    }

    private String agentThreadId(String agentName, String conversationId) {
        if (agentName == null || agentName.isBlank() || conversationId == null || conversationId.isBlank()) {
            return null;
        }
        return agentName.trim() + ":" + conversationId.trim();
    }

    private String idText(Long id) {
        return id == null ? "" : String.valueOf(id);
    }


    protected String toJson(Object value) {
        try {
            return objectMapper().writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    protected List<String> toStringList(JsonNode node) {
        List<String> values = new ArrayList<>();
        for (JsonNode item : node) {
            if (item != null && item.isTextual()) {
                String text = item.asText().trim();
                if (!text.isBlank()) {
                    values.add(text);
                }
            }
        }
        return values;
    }

    protected String defaultText(String text) {
        return text == null ? "" : text;
    }

    protected String defaultText(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    protected String defaultText(String text, String fallback) {
        return text == null || text.isBlank() ? fallback : text;
    }

    protected boolean booleanValue(Boolean value, boolean fallback) {
        return value == null ? fallback : value;
    }

    protected String defaultQuestion(String question, String fallback) {
        if (question == null || question.isBlank()) {
            return fallback;
        }
        return question;
    }

    protected ObjectMapper objectMapper() {
        if (objectMapper == null) {
            objectMapper = new ObjectMapper();
        }
        return objectMapper;
    }

    private String buildTriageControlInput(ConsultationState state, String userMessage, String lastQuestion) {
        return "triageActive: " + state.isTriageActive() + "\n"
                + "latestUserMessage: " + defaultText(userMessage) + "\n"
                + "lastQuestion: " + lastQuestion + "\n"
                + "activeSubjectId: " + state.getActiveSubjectId() + "\n"
                + "activeCaseId: " + state.getActiveCaseId();
    }

    @Data
    @NoArgsConstructor
    private static class TriageControlOutput {
        @JsonAlias({"decision", "controlAction"})
        @JsonPropertyDescription("Control action for the active triage turn. Allowed values: CONTINUE, CANCEL, RESTART.")
        private String action;
        @JsonPropertyDescription("Short user-facing reply when the action requires ending or restarting; otherwise empty.")
        private String reply;
        @JsonPropertyDescription("Brief reason for the selected control action.")
        private String reason;
    }

}
