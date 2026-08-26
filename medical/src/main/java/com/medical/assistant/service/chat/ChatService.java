package com.medical.assistant.service.chat;

import com.medical.assistant.dto.chat.ChatRequest;
import com.medical.assistant.dto.chat.ChatResponse;
import com.medical.assistant.dto.chat.ConversationDetailResponse;
import com.medical.assistant.dto.chat.ConversationListResponse;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;

import java.util.Map;

public interface ChatService {

    ChatResponse chat(String userId, ChatRequest request);

    Flux<ServerSentEvent<Map<String, Object>>> streamChat(String userId, ChatRequest request);

    ConversationDetailResponse getConversation(String userId, String conversationId);

    ConversationListResponse listRecentConversations(String userId, int limit);

    void deleteConversation(String userId, String conversationId);
}
