package com.medical.assistant.service.auth.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medical.assistant.dto.auth.LoginRequest;
import com.medical.assistant.dto.auth.LoginResponse;
import com.medical.assistant.dto.auth.MeResponse;
import com.medical.assistant.security.JwtTokenService;
import com.medical.assistant.service.auth.AuthService;
import com.medical.assistant.exception.AuthException;
import com.medical.assistant.exception.NotFoundException;
import com.medical.assistant.properties.JwtProperties;
import com.medical.assistant.entity.UserAccountDO;
import com.medical.assistant.mapper.UserAccountMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserAccountMapper userAccountMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final JwtProperties jwtProperties;

    public AuthServiceImpl(UserAccountMapper userAccountMapper,
                           PasswordEncoder passwordEncoder,
                           JwtTokenService jwtTokenService,
                           JwtProperties jwtProperties) {
        this.userAccountMapper = userAccountMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.jwtProperties = jwtProperties;
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        UserAccountDO user = userAccountMapper.selectOne(new LambdaQueryWrapper<UserAccountDO>()
                .eq(UserAccountDO::getUsername, request.username())
                .eq(UserAccountDO::getStatus, 1)
                .eq(UserAccountDO::getDeleted, 0)
                .last("limit 1"));

        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AuthException("username or password incorrect");
        }

        String token = jwtTokenService.generateToken(user.getUserId(), user.getUsername());
        return new LoginResponse(token, "Bearer", jwtProperties.getExpireSeconds());
    }

    @Override
    public MeResponse me(String userId) {
        UserAccountDO user = userAccountMapper.selectOne(new LambdaQueryWrapper<UserAccountDO>()
                .eq(UserAccountDO::getUserId, userId)
                .eq(UserAccountDO::getDeleted, 0)
                .last("limit 1"));
        if (user == null) {
            throw new NotFoundException("user not found");
        }
        return new MeResponse(user.getUserId(), user.getUsername(), user.getNickname(), user.getStatus());
    }
}
