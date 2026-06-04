package com.flashmall.common.auth;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;


@Component
public class InMemoryTokenStore implements TokenStore {
    private static final Duration TOKEN_TTL = Duration.ofHours(24);
    private final Map<String, TokenValue> tokenMap = new ConcurrentHashMap<>();

    @Override
    public String createToken(Long userId, String role) {
        String token = UUID.randomUUID().toString().replace("-", "");
        tokenMap.put(token, new TokenValue(userId, role, Instant.now().plus(TOKEN_TTL)));
        return token;
    }

    @Override
    public LoginUser getLoginUser(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        TokenValue value = tokenMap.get(token);
        if (value == null) {
            return null;
        }
        if (Instant.now().isAfter(value.expireAt())) {
            tokenMap.remove(token);
            return null;
        }
        return new LoginUser(value.userId(), value.role());
    }

    @Override
    public void removeToken(String token) {
        tokenMap.remove(token);
    }

    private record TokenValue(Long userId, String role, Instant expireAt) {
    }
}
