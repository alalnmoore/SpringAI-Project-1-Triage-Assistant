package com.medical.assistant.dto.auth;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
       String username,
       String password
) {
}
