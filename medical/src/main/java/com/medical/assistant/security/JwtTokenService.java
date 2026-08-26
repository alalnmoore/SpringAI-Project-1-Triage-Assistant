package com.medical.assistant.security;

import com.medical.assistant.exception.AuthException;
import com.medical.assistant.properties.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;

@Component
public class JwtTokenService {

    private final JwtProperties jwtProperties;

    public JwtTokenService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    public String generateToken(String userId, String username) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(jwtProperties.getExpireSeconds());

        return Jwts.builder()
                .subject(userId)
                .issuer(jwtProperties.getIssuer())
                .claim("username", username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(getKey())
                .compact();
    }

    public TokenPayload parseToken(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(getKey()).build().parseSignedClaims(token).getPayload();
            String userId = claims.getSubject();
            String username = claims.get("username", String.class);
            if (userId == null || userId.isBlank()) {
                throw new AuthException("invalid token");
            }
            return new TokenPayload(userId, username);
        } catch (Exception ex) {
            throw new AuthException("token invalid or expired");
        }
    }

    private SecretKey getKey() {
        byte[] raw = jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8);
        byte[] safe = raw.length >= 32 ? raw : Arrays.copyOf(raw, 32);
        return Keys.hmacShaKeyFor(safe);
    }

    public record TokenPayload(String userId, String username) {
    }
}
