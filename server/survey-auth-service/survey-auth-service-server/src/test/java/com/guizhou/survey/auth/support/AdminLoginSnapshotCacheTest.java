package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.common.auth.RedisKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminLoginSnapshotCacheTest {

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private HashOperations<String, Object, Object> hash;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private AdminLoginSnapshotCache cache;

    @BeforeEach
    void setUp() {
        cache = new AdminLoginSnapshotCache(redis, objectMapper);
    }

    @Test
    void get_parsesSnapshot() throws Exception {
        AdminLoginSnapshotCache.Snapshot snapshot = snapshot();
        when(redis.opsForHash()).thenReturn(hash);
        when(hash.get(RedisKeys.ADMIN_LOGIN_SNAPSHOT, "admin"))
                .thenReturn(objectMapper.writeValueAsString(snapshot));

        AdminLoginSnapshotCache.Snapshot loaded = cache.get("admin");

        assertNotNull(loaded);
        assertEquals("admin", loaded.getUsername());
        assertEquals("newpass", loaded.getPassword());
        assertEquals(7L, loaded.getRoleId());
    }

    @Test
    void get_whenRedisFails_returnsMiss() {
        when(redis.opsForHash()).thenThrow(new IllegalStateException("redis down"));

        assertNull(cache.get("admin"));
    }

    @Test
    void putIfAbsent_neverOverwritesConcurrentWrite() throws Exception {
        when(redis.opsForHash()).thenReturn(hash);

        cache.putIfAbsent(snapshot());

        verify(hash).putIfAbsent(eq(RedisKeys.ADMIN_LOGIN_SNAPSHOT), eq("admin"),
                eq(objectMapper.writeValueAsString(snapshot())));
    }

    @Test
    void put_whenWriteFails_deletesOldValue() throws Exception {
        when(redis.opsForHash()).thenReturn(hash);
        org.mockito.Mockito.doThrow(new IllegalStateException("redis down"))
                .when(hash).put(eq(RedisKeys.ADMIN_LOGIN_SNAPSHOT), eq("admin"), any(String.class));

        cache.put(snapshot());

        verify(hash).delete(RedisKeys.ADMIN_LOGIN_SNAPSHOT, "admin");
    }

    @Test
    void writeBatch_returnsWrittenCount() {
        when(redis.opsForHash()).thenReturn(hash);

        int written = cache.writeBatch(List.of(snapshot()));

        assertEquals(1, written);
        verify(hash).putAll(eq(RedisKeys.ADMIN_LOGIN_SNAPSHOT), any());
        verify(hash, never()).put(any(), any(), any());
    }

    private AdminLoginSnapshotCache.Snapshot snapshot() {
        SysUser user = new SysUser();
        user.setUsername("admin");
        user.setId(1L);
        user.setPassword("newpass");
        user.setStatus(1);
        user.setRoleId(7L);
        user.setOrgId(9L);
        user.setRealName("管理员");
        user.setMustChangePassword(0);
        return AdminLoginSnapshotCache.snapshotOf(user);
    }
}
