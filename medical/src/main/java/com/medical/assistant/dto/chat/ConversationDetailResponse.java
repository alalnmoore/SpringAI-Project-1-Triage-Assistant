package com.medical.assistant.dto.chat;

import java.time.LocalDateTime;
import java.util.List;

public record ConversationDetailResponse(String conversationId,
                                         String title,
                                         LocalDateTime lastMessageAt,
                                         List<ConversationMessageItem> messages) {
}
