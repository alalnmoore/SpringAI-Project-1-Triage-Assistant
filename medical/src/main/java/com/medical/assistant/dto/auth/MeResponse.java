package com.medical.assistant.dto.auth;

public record MeResponse(String userId, String username, String nickname, Integer status) {
}
