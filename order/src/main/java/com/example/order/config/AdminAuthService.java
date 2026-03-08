package com.example.order.config;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理端简单口令校验：写死密码 541030，通过后发放 token，请求 /api/admin/* 时校验 token。
 */
@Component
public class AdminAuthService {

    private static final String ADMIN_PASSWORD = "541030";

    private final Set<String> validTokens = ConcurrentHashMap.newKeySet();

    public boolean checkPassword(String password) {
        return ADMIN_PASSWORD.equals(password);
    }

    public String createToken() {
        String token = "admin-" + UUID.randomUUID().toString().replace("-", "");
        validTokens.add(token);
        return token;
    }

    public boolean validateToken(String token) {
        return token != null && validTokens.contains(token);
    }
}
