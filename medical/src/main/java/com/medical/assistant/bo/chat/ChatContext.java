package com.medical.assistant.bo.chat;

import com.medical.assistant.entity.ConversationMessageDO;

import java.util.List;

public record ChatContext(String userId,
                          Long conversationId,
                          String summaryText,
                          String conversationSubjectsJson,
                          List<ConversationMessageDO> recentMessages) {
}
