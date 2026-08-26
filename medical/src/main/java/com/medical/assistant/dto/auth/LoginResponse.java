package com.medical.assistant.dto.auth;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
}
