package com.medical.assistant.dto.chat;

import java.time.LocalDateTime;

public record ConversationSummary(String conversationId,
                                  String title,
                                  LocalDateTime lastMessageAt) {
}
