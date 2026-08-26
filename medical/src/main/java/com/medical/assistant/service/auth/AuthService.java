package com.medical.assistant.service.auth;

import com.medical.assistant.dto.auth.LoginRequest;
import com.medical.assistant.dto.auth.LoginResponse;
import com.medical.assistant.dto.auth.MeResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request);

    MeResponse me(String userId);
}
