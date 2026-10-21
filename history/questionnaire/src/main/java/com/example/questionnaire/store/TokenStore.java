package com.example.questionnaire.store;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory token storage to satisfy the requirement of storing values in JVM memory.
 * This acts as a simple session manager.
 * Updated to support multiple tokens per user (concurrent login).
 */
@Component
public class TokenStore {

    // Key: Username, Value: Set of Tokens
    // 使用 Set<String> 支持同一账号多端并发登录
    private final Map<String, Set<String>> userTokenMap = new ConcurrentHashMap<>();

    public void storeToken(String username, String token) {
        // 使用 computeIfAbsent 确保线程安全地初始化 Set
        // ConcurrentHashMap.newKeySet() 创建并发安全的 Set
        userTokenMap.computeIfAbsent(username, k -> ConcurrentHashMap.newKeySet()).add(token);
    }

    /**
     * 获取用户的任意一个有效 Token（通常用于调试或简单获取）
     * 注意：在多端登录场景下，无法确定获取的是哪一个 Token
     */
    public String getToken(String username) {
        Set<String> tokens = userTokenMap.get(username);
        if (tokens != null && !tokens.isEmpty()) {
            return tokens.iterator().next();
        }
        return null;
    }

    public void removeToken(String username) {
        userTokenMap.remove(username);
    }

    public boolean isTokenValid(String username, String token) {
        Set<String> storedTokens = userTokenMap.get(username);
        return storedTokens != null && storedTokens.contains(token);
    }
}
