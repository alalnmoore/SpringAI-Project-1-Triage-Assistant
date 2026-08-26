package com.medical.assistant.controller;

import com.medical.assistant.dto.chat.ConversationDetailResponse;
import com.medical.assistant.dto.chat.ConversationListResponse;
import com.medical.assistant.service.chat.ChatService;
import com.medical.assistant.security.RequestContext;
import com.medical.assistant.vo.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private final ChatService chatService;

    public ConversationController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/recent")
    public ApiResponse<ConversationListResponse> recent(
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return ApiResponse.success(chatService.listRecentConversations(RequestContext.getUserId(), limit));
    }

    @GetMapping("/{id}")
    public ApiResponse<ConversationDetailResponse> detail(@PathVariable("id") String id) {
        return ApiResponse.success(chatService.getConversation(RequestContext.getUserId(), id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") String id) {
        chatService.deleteConversation(RequestContext.getUserId(), id);
        return ApiResponse.success(null);
    }
}
