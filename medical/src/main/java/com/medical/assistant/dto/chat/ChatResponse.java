package com.medical.assistant.dto.chat;

public record ChatResponse(String conversationId,
                           String message,
                           boolean completed) {
}
