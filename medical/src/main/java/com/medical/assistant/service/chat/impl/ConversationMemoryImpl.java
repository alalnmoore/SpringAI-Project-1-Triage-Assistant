package com.medical.assistant.service.chat.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.medical.assistant.bo.agent.TriageWorkflowResult;
import com.medical.assistant.bo.chat.ChatContext;
import com.medical.assistant.constant.ConversationMessageRole;
import com.medical.assistant.entity.ConversationMessageDO;
import com.medical.assistant.mapper.ConversationMessageMapper;
import com.medical.assistant.service.chat.ConversationMemory;
import com.medical.assistant.util.chat.ChatContextAssembler;
import com.medical.assistant.util.chat.ChatMemoryCompactor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;

@Service
public class ConversationMemoryImpl implements ConversationMemory {

    private static final Logger log = LoggerFactory.getLogger(ConversationMemoryImpl.class);
    private final ConversationMessageMapper messageMapper;
    private final ChatContextAssembler contextAssembler;
    private final ChatMemoryCompactor memoryCompactor;

    public ConversationMemoryImpl(ConversationMessageMapper messageMapper,
                                  ChatContextAssembler contextAssembler,
                                  ChatMemoryCompactor memoryCompactor) {
        this.messageMapper = messageMapper;
        this.contextAssembler = contextAssembler;
        this.memoryCompactor = memoryCompactor;
    }

    @Override
    public Turn startTurn(Long conversationId,
                          String userMessage) {
        // 生成消息id
        Long messageId = IdWorker.getId();
        // 消息id同时也作为turnId
        Long turnId = messageId;
        // 构造消息
        ConversationMessageDO row = buildMessage(conversationId, turnId,
                ConversationMessageRole.USER, userMessage, null, true, true);
        row.setId(messageId);
        // 保存
        messageMapper.insert(row);
        // 返回turnId
        return new Turn(turnId, row);
    }

    @Override
    public void saveTriageUserMessage(Long conversationId,
                                      String userMessage) {
        ConversationMessageDO row = buildMessage(conversationId, null,
                ConversationMessageRole.USER, userMessage, null, true, false);
        messageMapper.insert(row);
    }

    // 该方法在保存模型回复的聊天消息时被调用
    @Override
    public void completeChatTurn(String userId,
                                 Long conversationId,
                                 Long turnId,
                                 String reply) {
        // 保存UI，模型可见的模型回复的消息
        saveAssistantMessage(conversationId, turnId, reply, true);
        // 触发压缩
        CompletableFuture.runAsync(() -> maintenanceAfterChatTurn(userId, conversationId));
    }

    @Override
    public void saveTriageAssistantMessage(Long conversationId,
                                           String reply) {
        saveAssistantMessage(conversationId, null, reply, false);
    }

    @Override
    public void saveTriageWorkflowContext(String userId,
                                          Long conversationId,
                                          Long turnId,
                                          TriageWorkflowResult triageWorkflowResult) {
        if (turnId == null) {
            return;
        }
        // 先默认分诊失败
        String caseJson = "Triage process ended prematurely";
        if (triageWorkflowResult != null) {
            // 构造分诊摘要
            caseJson = buildTriageWorkflowContextContent(triageWorkflowResult);
        }

        // 构造分诊摘要消息
        ConversationMessageDO row = buildMessage(conversationId, turnId,
                ConversationMessageRole.ASSISTANT,
                caseJson,
                null,
                false,
                true);
        // 淇濆瓨
        messageMapper.insert(row);
        // 异步触发消息压缩
        CompletableFuture.runAsync(() -> maintenanceAfterChatTurn(userId, conversationId));
    }

    @Override
    public void failTurn(String userId,
                         Long conversationId,
                         Long turnId,
                         String errorMessage,
                         boolean includeInContext,
                         LocalDateTime failedAt) {
        saveAssistantMessage(conversationId, turnId, errorMessage, includeInContext);
        if (includeInContext) {
            CompletableFuture.runAsync(() -> maintenanceAfterChatTurn(userId, conversationId));
        }
    }

    @Override
    public ChatContext assembleChatContext(String userId, Long conversationId) {
        return contextAssembler.assemble(userId, conversationId);
    }

    private void maintenanceAfterChatTurn(String userId, Long conversationId) {
        try {
            memoryCompactor.compact(userId, conversationId);
        } catch (RuntimeException ex) {
            ex.printStackTrace();
            log.warn("Chat memory maintenance failed, conversationId={}", conversationId, ex);
        }
    }

    private void saveAssistantMessage(Long conversationId,
                                      Long turnId,
                                      String content,
                                      boolean includeInContext) {
        ConversationMessageDO message = buildMessage(conversationId, turnId,
                ConversationMessageRole.ASSISTANT, content, null, true, includeInContext);
        messageMapper.insert(message);
    }

    private String buildTriageWorkflowContextContent(TriageWorkflowResult result) {
        StringBuilder builder = new StringBuilder();
        builder.append("[Triage Summary]\n");
        builder.append("subjectName=").append(defaultText(result.subjectName())).append('\n');
        builder.append("subjectAgeText=").append(defaultText(result.subjectAgeText())).append('\n');
        builder.append("subjectGender=").append(defaultText(result.subjectGender())).append('\n');
        builder.append("rawSymptom=").append(defaultText(result.rawSymptom())).append('\n');
        builder.append("normalizedSymptomDetails=").append(result.normalizedSymptomDetails() == null ? "[]" : result.normalizedSymptomDetails()).append('\n');
        builder.append("emergency=").append(result.emergency()).append('\n');
        builder.append("adviceDepartments=").append(result.adviceDepartments() == null ? "[]" : result.adviceDepartments()).append('\n');
        builder.append("finalAdvice=").append(defaultText(result.finalAdvice()));
        return builder.toString();
    }

    private ConversationMessageDO buildMessage(Long conversationId,
                                               Long turnId,
                                               String role,
                                               String content,
                                               String toolName,
                                               boolean visibleInUi,
                                               boolean includeInContext) {
        ConversationMessageDO row = new ConversationMessageDO();
        row.setConversationId(conversationId);
        row.setTurnId(turnId);
        row.setRole(role);
        row.setContent(content == null ? "" : content);
        row.setToolName(toolName);
        row.setVisibleInUi(visibleInUi ? 1 : 0);
        row.setIncludeInContext(includeInContext ? 1 : 0);
        row.setDeleted(0);
        return row;
    }


    private String defaultText(String text) {
        return text == null ? "" : text;
    }

}
