package com.medical.assistant.controller;

import com.medical.assistant.dto.chat.ChatRequest;
import com.medical.assistant.dto.chat.ChatResponse;
import com.medical.assistant.service.chat.ChatService;
import com.medical.assistant.security.RequestContext;
import com.medical.assistant.vo.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/message")
    public ApiResponse<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        return ApiResponse.success(chatService.chat(RequestContext.getUserId(), request));
    }

    @PostMapping(value = "/message/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Map<String, Object>>> streamChat(@Valid @RequestBody ChatRequest request) {
        String userId = RequestContext.getUserId();
        return chatService.streamChat(userId, request);
    }
}
