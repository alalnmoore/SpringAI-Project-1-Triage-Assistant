package com.medical.assistant.controller;

import com.medical.assistant.dto.auth.LoginRequest;
import com.medical.assistant.dto.auth.LoginResponse;
import com.medical.assistant.dto.auth.MeResponse;
import com.medical.assistant.service.auth.AuthService;
import com.medical.assistant.security.RequestContext;
import com.medical.assistant.vo.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(authService.login(request));
    }

    @GetMapping("/me")
    public ApiResponse<MeResponse> me() {
        return ApiResponse.success(authService.me(RequestContext.getUserId()));
    }
}
