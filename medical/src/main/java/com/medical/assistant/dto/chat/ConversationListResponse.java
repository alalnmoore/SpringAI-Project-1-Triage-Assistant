package com.medical.assistant.dto.chat;

import java.util.List;

public record ConversationListResponse(List<ConversationSummary> items) {
}
