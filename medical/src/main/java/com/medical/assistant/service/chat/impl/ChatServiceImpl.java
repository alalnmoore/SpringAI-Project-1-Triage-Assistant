package com.medical.assistant.service.chat.impl;

import com.alibaba.cloud.ai.graph.NodeOutput;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.medical.assistant.bo.agent.ConversationDispatchResult;
import com.medical.assistant.bo.agent.AgentStreamEvent;
import com.medical.assistant.dto.chat.ChatRequest;
import com.medical.assistant.dto.chat.ChatResponse;
import com.medical.assistant.dto.chat.ConversationDetailResponse;
import com.medical.assistant.dto.chat.ConversationListResponse;
import com.medical.assistant.dto.chat.ConversationMessageItem;
import com.medical.assistant.dto.chat.ConversationSummary;
import com.medical.assistant.entity.ConversationDO;
import com.medical.assistant.entity.ConversationMessageDO;
import com.medical.assistant.exception.NotFoundException;
import com.medical.assistant.mapper.ConversationMapper;
import com.medical.assistant.mapper.ConversationMessageMapper;
import com.medical.assistant.service.chat.ChatService;
import com.medical.assistant.service.chat.ConversationMemory;
import com.medical.assistant.store.chat.ConversationChatSummaryStore;
import com.medical.assistant.workflow.agent.MedicalConversationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ChatServiceImpl implements ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatServiceImpl.class);
    private static final String STREAM_ERROR_MESSAGE = "Message processing failed. Please retry later.";
    private static final String EMPTY_REPLY_FALLBACK = "Unable to generate a response. Please retry later.";

    private final ConversationMapper conversationMapper;
    private final ConversationMessageMapper conversationMessageMapper;
    private final MedicalConversationManager medicalConversationManager;
    private final ConversationMemory conversationMemory;
    private final ConversationChatSummaryStore chatSummaryStore;

    @Autowired
    public ChatServiceImpl(ConversationMapper conversationMapper,
                           ConversationMessageMapper conversationMessageMapper,
                           MedicalConversationManager medicalConversationManager,
                           ConversationMemory conversationMemory,
                           ConversationChatSummaryStore chatSummaryStore) {
        this.conversationMapper = conversationMapper;
        this.conversationMessageMapper = conversationMessageMapper;
        this.medicalConversationManager = medicalConversationManager;
        this.conversationMemory = conversationMemory;
        this.chatSummaryStore = chatSummaryStore;
    }

    @Override
    public ChatResponse chat(String userId, ChatRequest request) {
        // 解析会话，如果会话id不存在则创建新会话
        ConversationDO conversation = resolveConversation(userId, request);

        // 执行分诊或者聊天
        ConversationDispatchResult dispatchResult = medicalConversationManager.dispatch(
                userId,
                conversation.getId(),
                request.message());

        // 返回响应
        return new ChatResponse(
                idText(conversation.getId()),
                dispatchResult.reply(),
                dispatchResult.completed());
    }

    @Override
    public Flux<ServerSentEvent<Map<String, Object>>> streamChat(String userId, ChatRequest request) {
        // 解析会话，如果会话id不存在则创建新会话
        ConversationDO conversation = resolveConversation(userId, request);
        // 将流式分发事件转换为SSE事件流
        return medicalConversationManager.streamDispatch(
                        userId,
                        conversation.getId(),
                        request.message())
                .map(event -> sseEventForAgentEvent(event, new StreamTurnContext(userId, request, conversation)))
                .onErrorResume(ex -> errorEventStream(conversation, null));
    }

    private Flux<ServerSentEvent<Map<String, Object>>> errorEventStream(ConversationDO conversation,
                                                                        Long turnId) {
        return Flux.just(persistAndBuildErrorEvent(conversation, turnId));
    }

    @Override
    public ConversationDetailResponse getConversation(String userId, String conversationId) {
        ConversationDO conversation = getOwnedConversation(userId, conversationId);
        List<ConversationMessageItem> messages = conversationMessageMapper.selectList(new LambdaQueryWrapper<ConversationMessageDO>()
                        .eq(ConversationMessageDO::getConversationId, conversation.getId())
                        .eq(ConversationMessageDO::getVisibleInUi, 1)
                        .eq(ConversationMessageDO::getDeleted, 0)
                        .orderByAsc(ConversationMessageDO::getId))
                .stream()
                .map(m -> new ConversationMessageItem(m.getRole(), m.getContent()))
                .toList();
        return new ConversationDetailResponse(idText(conversation.getId()), conversation.getTitle(),
                conversation.getUpdatedAt(), messages);
    }

    @Override
    public ConversationListResponse listRecentConversations(String userId, int limit) {
        int safeLimit = limit <= 0 ? 10 : Math.min(limit, 50);
        List<ConversationSummary> items = conversationMapper.selectList(new LambdaQueryWrapper<ConversationDO>()
                        .eq(ConversationDO::getUserId, userId)
                        .eq(ConversationDO::getDeleted, 0)
                        .orderByDesc(ConversationDO::getUpdatedAt)
                        .last("limit " + safeLimit))
                .stream()
                .map(c -> new ConversationSummary(idText(c.getId()), c.getTitle(), c.getUpdatedAt()))
                .toList();
        return new ConversationListResponse(items);
    }

    @Override
    @Transactional
    public void deleteConversation(String userId, String conversationId) {
        ConversationDO conversation = getOwnedConversation(userId, conversationId);
        Long conversationDbId = conversation.getId();
        conversationMapper.update(null, new LambdaUpdateWrapper<ConversationDO>()
                .set(ConversationDO::getDeleted, 1)
                .set(ConversationDO::getUpdatedAt, LocalDateTime.now())
                .eq(ConversationDO::getId, conversationDbId)
                .eq(ConversationDO::getUserId, userId)
                .eq(ConversationDO::getDeleted, 0));

        conversationMessageMapper.update(null, new LambdaUpdateWrapper<ConversationMessageDO>()
                .set(ConversationMessageDO::getDeleted, 1)
                .eq(ConversationMessageDO::getConversationId, conversationDbId)
                .eq(ConversationMessageDO::getDeleted, 0));

        chatSummaryStore.delete(userId, conversationDbId);
    }

    private ConversationDO resolveConversation(String userId, ChatRequest request) {
        if (!StringUtils.hasText(request.conversationId())) {
            // 如果会话id不存在说明用户是在一个新建的会话中第一次发送消息，就创建这个会话，会话的标题默认为用户发送的第一条消息
            ConversationDO conversation = new ConversationDO();
            conversation.setUserId(userId);
            conversation.setTitle(buildTitle(request.message()));
            conversation.setTriageActive(0);
            conversation.setDeleted(0);
            conversation.setCreatedAt(LocalDateTime.now());
            conversation.setUpdatedAt(LocalDateTime.now());
            conversationMapper.insert(conversation);
            return conversation;
        }
        // 查询conversationId对应的会话信息
        Long conversationDbId = Long.parseLong(request.conversationId());
        ConversationDO conversation = conversationMapper.selectById(conversationDbId);
        if (conversation == null) {
            throw new NotFoundException("conversation not found");
        }
        // 校验会话归属，防止越权访问其他用户的会话
        if (!userId.equals(conversation.getUserId())) {
            throw new NotFoundException("conversation not found");
        }
        return conversation;
    }

    private ConversationDO getOwnedConversation(String userId, String conversationId) {
        Long conversationDbId = parseConversationId(conversationId);
        ConversationDO conversation = conversationMapper.selectById(conversationDbId);
        if (conversation == null) {
            throw new NotFoundException("conversation not found");
        }
        // 校验会话归属，防止越权访问其他用户的会话
        if (!userId.equals(conversation.getUserId())) {
            throw new NotFoundException("conversation not found");
        }
        return conversation;
    }

    // 将流式分诊或者流式聊天的结果统一返回给前端
    private ServerSentEvent<Map<String, Object>> sseEventForAgentEvent(AgentStreamEvent event,
                                                                       StreamTurnContext context) {
        // 流式分诊过程中的节点结果
        if (AgentStreamEvent.Type.NODE.equals(event.type())) {
            return nodeOutputEvent(event.nodeOutput(), context.conversation().getId());
        }
        // 流式聊天过程中的chunk
        if (AgentStreamEvent.Type.MESSAGE_DELTA.equals(event.type())) {
            return messageDeltaEvent(context.conversation().getId(), event.deltaText());
        }
        // 流式聊天结束，或者 流式分诊结束
        return resultEvent(
                event.result(),
                context.conversation());
    }

    private ServerSentEvent<Map<String, Object>> nodeOutputEvent(NodeOutput nodeOutput,
                                                                 Long conversationId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("conversationId", idText(conversationId));
        payload.put("node", nodeOutput.node());
        return ServerSentEvent.builder(payload)
                .event("node_done")
                .build();
    }

    private boolean shouldEmitSseEvent(AgentStreamEvent event) {
        if (!AgentStreamEvent.Type.NODE.equals(event.type())) {
            // 如果不是分诊工作流的节点，则不忽略
            return true;
        }
        // 否则如果是分诊工作流返回的节点，只有不是END节点才返回ture不忽略
        NodeOutput nodeOutput = event.nodeOutput();
        return nodeOutput != null && !nodeOutput.isEND();
    }

    private ServerSentEvent<Map<String, Object>> resultEvent(ConversationDispatchResult dispatchResult,
                                                             ConversationDO conversation) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("conversationId", idText(conversation.getId()));
        payload.put("reply", dispatchResult.reply());
        payload.put("completed", dispatchResult.completed());
        return ServerSentEvent.builder(payload)
                .event("done")
                .build();
    }

    private ServerSentEvent<Map<String, Object>> messageDeltaEvent(Long conversationId, String delta) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("conversationId", idText(conversationId));
        payload.put("text", delta == null ? "" : delta);
        return ServerSentEvent.builder(payload)
                .event("message_delta")
                .build();
    }


    private ServerSentEvent<Map<String, Object>> errorEvent(Long conversationId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("conversationId", idText(conversationId));
        payload.put("message", STREAM_ERROR_MESSAGE);
        return ServerSentEvent.builder(payload)
                .event("error")
                .build();
    }

    private ServerSentEvent<Map<String, Object>> persistAndBuildErrorEvent(ConversationDO conversation, Long turnId) {
        if (conversation == null) {
            return errorEvent(null);
        }
        persistErrorMessage(conversation, turnId);
        return errorEvent(conversation.getId());
    }
    private void persistErrorMessage(ConversationDO conversation, Long turnId) {
        LocalDateTime failedAt = LocalDateTime.now();
        conversationMemory.failTurn(conversation.getUserId(), conversation.getId(), turnId,
                STREAM_ERROR_MESSAGE, turnId != null, failedAt);
    }


    private Long parseConversationId(String conversationId) {
        try {
            return Long.valueOf(conversationId);
        } catch (RuntimeException ex) {
            throw new NotFoundException("conversation not found");
        }
    }

    private String idText(Long id) {
        return id == null ? null : String.valueOf(id);
    }

    private record StreamTurnContext(String userId,
                                     ChatRequest request,
                                     ConversationDO conversation) {
    }

    private String buildTitle(String message) {
        if (message == null || message.isBlank()) {
            return "New conversation";
        }
        String normalized = message.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= 30) {
            return normalized;
        }
        return normalized.substring(0, 30) + "...";
    }
}
