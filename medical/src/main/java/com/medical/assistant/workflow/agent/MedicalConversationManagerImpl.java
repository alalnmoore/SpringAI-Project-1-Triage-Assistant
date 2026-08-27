package com.medical.assistant.workflow.agent;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.medical.assistant.bo.agent.ConversationDispatchResult;
import com.medical.assistant.bo.agent.AgentStreamEvent;
import com.medical.assistant.bo.agent.TriageWorkflowResult;
import com.medical.assistant.bo.chat.IntentRouteDecision;
import com.medical.assistant.bo.chat.IntentType;
import com.medical.assistant.bo.consultation.ConsultationState;
import com.medical.assistant.bo.chat.ChatContext;
import com.medical.assistant.entity.ConversationDO;
import com.medical.assistant.service.chat.ConversationMemory;
import com.medical.assistant.store.consultation.ConsultationCaseStore;
import com.medical.assistant.store.consultation.ConsultationStateStore;
import com.medical.assistant.store.graph.GraphCheckpointStore;
import com.medical.assistant.workflow.MedicalTriageWorkflow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class MedicalConversationManagerImpl implements MedicalConversationManager {

    private static final Logger log = LoggerFactory.getLogger(MedicalConversationManagerImpl.class);
    private static final String TRIAGE_STATE_INVALID_MESSAGE = "本次分诊结果异常终止，请稍后重试";
    private static final String CHAT_DEFAULT_REPLY = "我在。你可以继续描述情况；如果需要分诊，我会进入分诊流程。";
    private static final String CHAT_ERROR_MESSAGE = "聊天服务暂时不可用，请稍后再试。";

    private final RouterAgent routerAgent;
    private final ConsultationStateStore consultationStateStore;
    private final MedicalTriageWorkflow medicalTriageWorkflow;
    private final UserChatAgent userChatAgent;
    private final ConversationMemory conversationMemory;

    @Autowired
    private GraphCheckpointStore graphCheckpointStore;
    @Autowired
    ConsultationCaseStore caseStore;

    public MedicalConversationManagerImpl(RouterAgent routerAgent,
                                          ConsultationStateStore consultationStateStore,
                                          MedicalTriageWorkflow medicalTriageWorkflow,
                                          UserChatAgent userChatAgent,
                                          ConversationMemory conversationMemory) {
        this.routerAgent = routerAgent;
        this.consultationStateStore = consultationStateStore;
        this.medicalTriageWorkflow = medicalTriageWorkflow;
        this.userChatAgent = userChatAgent;
        this.conversationMemory = conversationMemory;
    }

    @Override
    public ConversationDispatchResult dispatch(String userId,
                                               Long conversationId,
                                               String message) {
        // 构造RunnableConfig对象, 主要是基于conversationId设置threadId
        RunnableConfig config = buildFlowConfig(conversationId);
        // 判断当前会话是否正在分诊中
        Boolean isTriageActive = consultationStateStore.isTriageActive(conversationId);
        if (isTriageActive) {
            return executeResumedConsultation(config, userId, conversationId, message);
        }

        // 路由用户意图：普通聊天走聊天Agent，明确分诊诉求才开启新的分诊
        IntentRouteDecision decision = routerAgent.route(message);
        if (IntentType.CHAT.equals(decision.intent())) {
            return executeChat(userId, conversationId, message);
        }

        // 开启一次新的分诊, 创建新的ConsultationState对象
        ConsultationState consultationState = consultationStateStore.newConsultationState(userId, conversationId);
        return executeNewConsultation(
                consultationState,
                config,
                conversationId,
                userId,
                message);


    }

    @Override
    public Flux<AgentStreamEvent> streamDispatch(String userId,
                                                 Long conversationId,
                                                 String message) {
        // 构造RunnableConfig对象, 主要是基于conversationId设置threadId
        RunnableConfig config = buildFlowConfig(conversationId);
        // 判断当前会话是否正在分诊中
        Boolean isTriageActive = consultationStateStore.isTriageActive(conversationId);
        if (isTriageActive) {
            return streamResumedConsultation(config, userId, conversationId, message);
        }

        // 路由用户意图：普通聊天走聊天Agent，明确分诊诉求才开启新的分诊
        IntentRouteDecision decision = routerAgent.route(message);
        if (IntentType.CHAT.equals(decision.intent())) {
            return streamChat(userId, conversationId, message);
        }

        // 开启一次新的分诊, 创建新的ConsultationState对象
        ConsultationState consultationState = consultationStateStore.newConsultationState(userId, conversationId);
        return streamNewConsultation(consultationState, config, conversationId, userId, message);
    }

    // 执行普通聊天的流式版本：开启一轮对话，组装上下文，流式调用聊天Agent
    private Flux<AgentStreamEvent> streamChat(String userId,
                                              Long conversationId,
                                              String message) {
        // 开启一轮对话，保存用户消息并获取turnId（方法级变量，供正常路径与异常路径共用）
        ConversationMemory.Turn turn = null;
        try {
            turn = conversationMemory.startTurn(conversationId, message);
            // 提取为effectively final，供lambda引用
            Long turnId = turn.turnId();
            // 组装发送给模型的上下文（历史摘要、病患列表、最近消息）
            ChatContext context = conversationMemory.assembleChatContext(userId, conversationId);
            // 累积流式回复的完整文本，用于结束事件和持久化
            StringBuilder fullReply = new StringBuilder();
            // 流式调用聊天Agent，将文本增量转换为MESSAGE_DELTA事件，边累积边推送
            return userChatAgent.streamExecute(userId, conversationId, turnId, context)
                    // 流式调用失败时，返回错误消息并继续正常完成流程
                    .onErrorResume(ex -> {
                        log.warn("Failed to stream chat reply. conversationId={}, turnId={}",
                                conversationId, turnId, ex);
                        return Flux.just(CHAT_ERROR_MESSAGE);
                    })
                    .doOnNext(fullReply::append)
                    .map(AgentStreamEvent::messageDelta)
                    // 增量流结束后追加一个result事件，携带完整回复标记结束
                    .concatWith(Flux.defer(() -> Flux.just(AgentStreamEvent.result(
                            new ConversationDispatchResult(fullReply.toString(), false)))))
                    // 流式回复结束后持久化本轮聊天消息
                    .doOnComplete(() -> conversationMemory.completeChatTurn(
                            userId, conversationId, turnId, fullReply.toString()));
        } catch (Exception ex) {
            log.warn("Failed to stream chat. conversationId={}, userId={}", conversationId, userId, ex);
            // 如果startTurn已成功（用户消息已落库），补一条失败助手消息保持轮次完整；否则不落库
            if (turn != null) {
                conversationMemory.failTurn(userId, conversationId, turn.turnId(),
                        CHAT_ERROR_MESSAGE, true, LocalDateTime.now());
            }
            return Flux.just(AgentStreamEvent.result(
                    new ConversationDispatchResult(CHAT_ERROR_MESSAGE, false)));
        }
    }

    // 开启一次新的分诊并流式执行
    private Flux<AgentStreamEvent> streamNewConsultation(ConsultationState state,
                                                         RunnableConfig config,
                                                         Long conversationId,
                                                         String userId,
                                                         String message) {
        try {
            // 设置ConsultationState对象的默认值，更新conversation表中的分诊状态等字段
            consultationStateStore.saveTriageStarted(state);
            // 构造输入的Map，主要包括用户当前的message以及ConsultationState对象
            Map<String, Object> input = buildWorkflowInput(state, message);
            // 流式执行分诊工作流，将节点输出转换为AgentStreamEvent
            return medicalTriageWorkflow.stream(input, config)
                    .map(this::streamEventForNodeOutput);
        } catch (Exception ex) {
            log.warn("Failed to stream new consultation. conversationId={}, threadId={}",
                    conversationId, config.threadId().orElse(null), ex);
            return Flux.just(AgentStreamEvent.result(
                    new ConversationDispatchResult(TRIAGE_STATE_INVALID_MESSAGE, true)));
        }
    }

    // 继续恢复执行进行中的分诊（流式）
    private Flux<AgentStreamEvent> streamResumedConsultation(RunnableConfig config,
                                                             String userId,
                                                             Long conversationId,
                                                             String message) {
        try {
            // 针对中断恢复构造RunnableConfig对象
            RunnableConfig resumeConfig = buildResumeConfig(config, message);
            // 流式执行恢复的分诊工作流，将节点输出转换为AgentStreamEvent
            return medicalTriageWorkflow.stream((Map<String, Object>) null, resumeConfig)
                    .map(this::streamEventForNodeOutput);
        } catch (Exception ex) {
            log.warn("Failed to stream resumed consultation. conversationId={}, threadId={}",
                    conversationId, config.threadId().orElse(null), ex);
            return Flux.just(AgentStreamEvent.result(
                    new ConversationDispatchResult(TRIAGE_STATE_INVALID_MESSAGE, true)));
        }
    }

    private AgentStreamEvent streamEventForNodeOutput(NodeOutput nodeOutput) {
        if (nodeOutput.isEND()) {
            // 如果是end节点
            OverAllState finalState = nodeOutput.state();
            // 构造分诊结果对象，保存分诊结果的摘要消息(触发压缩)，释放分诊工作流执行过程中保存的状态
            ConversationDispatchResult result = completeFromFinalState(finalState);
            // 返回分诊结果
            return AgentStreamEvent.result(result);
        }
        if (isWaitNode(nodeOutput)) {
            // 如果是wait节点，说明触发了中断
            OverAllState waitState = nodeOutput.state();
            ConversationDispatchResult result = buildWaitingPromptResult(waitState);
            return AgentStreamEvent.result(result);
        }
        // 如果不是END节点则原样返回节点输出
        return AgentStreamEvent.node(nodeOutput);
    }

    private boolean isWaitNode(NodeOutput nodeOutput) {
        String node = nodeOutput.node();
        return MedicalTriageWorkflow.NODE_WAIT_SUBJECT_INPUT.equals(node)
                || MedicalTriageWorkflow.NODE_WAIT_CASE_INPUT.equals(node)
                || MedicalTriageWorkflow.NODE_WAIT_SLOT_INPUT.equals(node)
                || MedicalTriageWorkflow.NODE_WAIT_SYMPTOM_ALIGN_SELECTION.equals(node);
    }

    private boolean isResumeReleasedWaitNode(NodeOutput nodeOutput) {
        if (!isWaitNode(nodeOutput)) {
            return false;
        }
        OverAllState state = nodeOutput.state();
        return state != null
                && Boolean.TRUE.equals(state.value(MedicalTriageWorkflow.KEY_HUMAN_RESUME, Boolean.class).orElse(false));
    }

    private ConversationDispatchResult buildWaitingPromptResult(OverAllState waitState) {
        // 获取OverAllState中的ConsultationState
        ConsultationState state = medicalTriageWorkflow.resolveSessionState(waitState);
        // 取出触发中断时要发送给用户的消息
        String message = medicalTriageWorkflow.resolveWaitPrompt(waitState);
        ConversationDispatchResult result = new ConversationDispatchResult(message, false);
        // 保存这条仅UI可见的消息
        persistTriageResult(state.getConversationId(), state.getUserId().toString(), null, result, null);
        return result;
    }

    private ConversationDispatchResult executeNewConsultation(ConsultationState state,
                                                              RunnableConfig config,
                                                              Long conversationId,
                                                              String userId,
                                                              String message) {

        try {
            // 设置ConsultationState对象的默认值，更新conversation表中的分诊状态等字段
            consultationStateStore.saveTriageStarted(state);
            // 构造输入的Map，主要包括用户当前的message以及ConsultationState对象
            Map<String, Object> input = buildWorkflowInput(state, message);
            Optional<OverAllState> maybeState = medicalTriageWorkflow.invoke(input, config);
            // 获取OverAllState对象，如果获取不到则抛出异常
            OverAllState finalState = maybeState.orElseThrow(
                    () -> new IllegalStateException("New consultation workflow completed without final state."));
            // 构造返回值，清理本次分诊的运行时状态
            return completeFromFinalState(finalState);
        } catch (Exception ex) {
            log.warn("Failed to start consultation workflow. conversationId={}, threadId={}",
                    conversationId,
                    config.threadId().orElse(null),
                    ex);
            ex.printStackTrace();
            // 构造代表异常的分诊结果对象
            return terminateInvalidTriage(conversationId, userId);
        }
    }

    // 继续恢复执行进行中的分诊流程
    private ConversationDispatchResult executeResumedConsultation(RunnableConfig config,
                                                                  String userId,
                                                                  Long conversationId,
                                                                  String message) {
        // 针对中断恢复构造RunnableConfig对象
        RunnableConfig resumeConfig = buildResumeConfig(config, message);
        try {
            Optional<OverAllState> maybeState = medicalTriageWorkflow.invoke((Map<String, Object>) null, resumeConfig);
            OverAllState finalState = maybeState.orElseThrow(
                    () -> new IllegalStateException("Resumed consultation workflow completed without final state."));
            // 构造最终响应的结果
            return completeFromFinalState(finalState);
        } catch (Exception ex) {
            ex.printStackTrace();
            log.warn("Failed to resume active consultation workflow. conversationId={}, threadId={}",
                    conversationId,
                    config.threadId().orElse(null),
                    ex);
            // 如果抛出异常，则认为本次分诊过程终止：
            // 修改conversation表中记录的分诊状态为已结束，清理activeSubjectId，activeCaseId
            // 返回表示无效的分诊结果的ConversationDispatchResult对象
            return terminateInvalidTriage(conversationId, userId);
        }
    }


    private ConversationDispatchResult terminateInvalidTriage(Long conversationId, String userId) {
        // 构造异常返回结果
        ConversationDispatchResult invalidResult = invalidTriageStateResult();


        // 如果有病例，则更新case表中的数据为异常终止
        ConversationDO conversationDO = consultationStateStore.getById(conversationId);
        if (conversationDO != null && conversationDO.getActiveCaseId() != null) {
            caseStore.markTerminal(conversationDO.getActiveCaseId(), null
                    , MedicalTriageWorkflow.OUTCOME_ERROR, invalidResult.reply());
        }

        // 清理会话状态
        consultationStateStore.clearConversationTriageState(conversationId);

        // 清理本次分诊的运行时状态
        graphCheckpointStore.deleteWorkflowCheckpoint(conversationId.toString());
        return invalidResult;
    }

    // 执行普通聊天：开启一轮对话，组装上下文，调用聊天Agent
    private ConversationDispatchResult executeChat(String userId,
                                                   Long conversationId,
                                                   String message) {
        try {
            // 开启一轮对话，保存用户消息并获取turnId
            ConversationMemory.Turn turn = conversationMemory.startTurn(conversationId, message);
            // 组装发送给模型的上下文（历史摘要、病患列表、最近消息）
            ChatContext context = conversationMemory.assembleChatContext(userId, conversationId);
            // 调用聊天Agent，获取模型回复
            String reply = userChatAgent.execute(userId, conversationId, turn.turnId(), context);
            return new ConversationDispatchResult(reply, false);
        } catch (Exception ex) {
            log.warn("Failed to execute chat. conversationId={}, userId={}", conversationId, userId, ex);
            return new ConversationDispatchResult(CHAT_ERROR_MESSAGE, false);
        }
    }

    private Map<String, Object> buildWorkflowInput(ConsultationState state, String message) {
        Map<String, Object> input = new HashMap<>();
        input.put(MedicalTriageWorkflow.KEY_SESSION_STATE, state);
        input.put(MedicalTriageWorkflow.KEY_USER_MESSAGE, message);
        return input;
    }

    private RunnableConfig buildResumeConfig(RunnableConfig config, String userMessage) {
        RunnableConfig resumeConfig = RunnableConfig.builder(config)
                .resume()
                // 将用户消息添加到OverAllState对象
                .addStateUpdate(Map.of(MedicalTriageWorkflow.KEY_USER_MESSAGE, userMessage == null ? "" : userMessage))
                .build();
        return resumeConfig;
    }

    private ConversationDispatchResult invalidTriageStateResult() {
        return new ConversationDispatchResult(
                TRIAGE_STATE_INVALID_MESSAGE,
                true);
    }

    private ConversationDispatchResult completeFromFinalState(OverAllState finalState) {
        // 获取ConsultationState对象
        ConsultationState latestState = medicalTriageWorkflow.resolveSessionState(finalState);
        // 获取outcome
        String outcome = medicalTriageWorkflow.resolveOutcome(finalState);
        // 获取节点放入latestState的消息
        String message = medicalTriageWorkflow.resolveMessage(finalState);

        // 判断是不是流程结束了，OUTCOME_CANCEL表示异常终止，OUTCOME_FINALIZE表示正常终止
        boolean completed = MedicalTriageWorkflow.OUTCOME_FINALIZE.equals(outcome)
                || MedicalTriageWorkflow.OUTCOME_CANCEL.equals(outcome);

        // 返回结果
        ConversationDispatchResult result = new ConversationDispatchResult(
                message,
                completed);
        if (completed) {
            // 释放本次分诊所保存的所有状态
            graphCheckpointStore.deleteWorkflowCheckpoint(String.valueOf(latestState.getConversationId()));
        }
        return result;
    }

    private void persistTriageResult(Long conversationId,
                                     String userId,
                                     ConsultationState state,
                                     ConversationDispatchResult result,
                                     String outcome) {
        // 保存本次返回给用户的消息
        conversationMemory.saveTriageAssistantMessage(conversationId, result.reply());
        if (!result.completed()) {
            return;
        }

        TriageWorkflowResult triageWorkflowResult = buildTriageWorkflowResult(state, outcome, result.reply());
        // 如果当前分诊结束，则保存一条隐藏消息，消息的turnId同开启分诊的那条消息的turnId
        Long turnId = consultationStateStore.findActiveTriageTurnId(conversationId);
        // 保存隐藏消息——本次分诊结果的摘要
        conversationMemory.saveTriageWorkflowContext(
                userId,
                conversationId,
                turnId,
                triageWorkflowResult);
        // 清除会话中所保存的本次分诊的turnId
        consultationStateStore.clearActiveTriageTurnId(conversationId);
    }

    private TriageWorkflowResult buildTriageWorkflowResult(ConsultationState state,
                                                           String outcome,
                                                           String finalMessage) {
        boolean normalFinished = MedicalTriageWorkflow.OUTCOME_FINALIZE.equals(outcome);

        if (!normalFinished) {
            // 如果非正常终止
            return null;
        }
        // 分诊过程正常终止
        ConsultationState.Subject subject = state.getCurrentSubject();
        ConsultationState.CaseContext context = state.currentCaseContextOrNull();
        return new TriageWorkflowResult(
                subject.getDisplayName().trim(),
                subject.getAgeText().trim(),
                subject.getGender().trim(),
                context.getRawSymptom().trim(),
                normalizedSymptomDetails(context.getNormalizedSymptomDetails()),
                context.getEmergency(),
                context == null || context.getAdviceDepartments() == null ? List.of() : context.getAdviceDepartments(),
                finalMessage.trim());
    }

    // 将每一个症状拼接为固定格式的字符串, 格式为： 原始症状 -> 归一化症状(症状类型)
    private List<String> normalizedSymptomDetails(List<ConsultationState.ResolvedSymptom> details) {
        if (details == null || details.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (ConsultationState.ResolvedSymptom detail : details) {
            if (detail == null || !hasText(detail.getNormalizedSymptom())) {
                continue;
            }
            StringBuilder builder = new StringBuilder();
            builder.append(defaultText(detail.getRawSymptom()).trim())
                    .append(" -> ")
                    .append(detail.getNormalizedSymptom().trim());
            if (hasText(detail.getSymptomType())) {
                builder.append(" (").append(detail.getSymptomType().trim()).append(')');
            }
            result.add(builder.toString().trim());
        }
        return result;
    }

    private RunnableConfig buildFlowConfig(Long conversationId) {
        RunnableConfig.Builder builder = RunnableConfig.builder();
        String conversationIdText = String.valueOf(conversationId);
        // 设置threadId
        builder.threadId(conversationIdText);

        return builder.build();
    }


    private String defaultText(String text) {
        return text == null ? "" : text;
    }

    private boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

}

