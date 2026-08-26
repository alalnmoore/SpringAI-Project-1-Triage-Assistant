package com.medical.assistant.service.chat;

import com.medical.assistant.bo.agent.TriageWorkflowResult;
import com.medical.assistant.bo.chat.ChatContext;
import com.medical.assistant.entity.ConversationMessageDO;

import java.time.LocalDateTime;

public interface ConversationMemory {

    Turn startTurn(Long conversationId,
                   String userMessage);

    void saveTriageUserMessage(Long conversationId,
                               String userMessage);

    void completeChatTurn(String userId,
                          Long conversationId,
                          Long turnId,
                          String reply);

    void saveTriageAssistantMessage(Long conversationId,
                                    String reply);

    void saveTriageWorkflowContext(String userId,
                                   Long conversationId,
                                   Long turnId,
                                   TriageWorkflowResult triageWorkflowResult);

    void failTurn(String userId,
                  Long conversationId,
                  Long turnId,
                  String errorMessage,
                  boolean includeInContext,
                  LocalDateTime failedAt);

    ChatContext assembleChatContext(String userId, Long conversationId);

    record Turn(Long turnId, ConversationMessageDO userMessage) {
    }
}
