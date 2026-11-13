package com.guizhou.survey.auth.support;

import com.guizhou.survey.common.auth.RedisKeys;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisStringCommands;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SessionRevokerTest {

    @Test
    void batchInvalidationIncrementsEachAdminVersionOnceWithoutScanningTokens() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        RedisConnection connection = mock(RedisConnection.class);
        RedisStringCommands commands = mock(RedisStringCommands.class);
        when(connection.stringCommands()).thenReturn(commands);
        when(redis.executePipelined(any(RedisCallback.class))).thenAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            callback.doInRedis(connection);
            return List.of();
        });

        new SessionRevoker(redis, new com.fasterxml.jackson.databind.ObjectMapper())
                .invalidateAdminSessions(List.of(1L, 2L, 1L));

        verify(commands).incr(argThat(key -> Arrays.equals(key,
                RedisKeys.adminVersion(1L).getBytes(StandardCharsets.UTF_8))));
        verify(commands).incr(argThat(key -> Arrays.equals(key,
                RedisKeys.adminVersion(2L).getBytes(StandardCharsets.UTF_8))));
    }
}
