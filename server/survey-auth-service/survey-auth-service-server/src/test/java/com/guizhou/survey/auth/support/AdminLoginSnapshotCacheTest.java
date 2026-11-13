package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.entity.SysUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminLoginSnapshotCacheTest {

    @Mock
    private ShadowHashSnapshotStore snapshotStore;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private AdminLoginSnapshotCache cache;

    @BeforeEach
    void setUp() {
        cache = new AdminLoginSnapshotCache(snapshotStore, objectMapper);
    }

    @Test
    void get_parsesSnapshot() throws Exception {
        AdminLoginSnapshotCache.Snapshot snapshot = snapshot();
        when(snapshotStore.get("admin", "admin"))
                .thenReturn(objectMapper.writeValueAsString(snapshot));

        AdminLoginSnapshotCache.Snapshot loaded = cache.get("admin");

        assertNotNull(loaded);
        assertEquals("admin", loaded.getUsername());
        assertEquals("newpass", loaded.getPassword());
        assertEquals(7L, loaded.getRoleId());
    }

    @Test
    void get_whenRedisFails_returnsMiss() {
        when(snapshotStore.get("admin", "admin"))
                .thenThrow(new IllegalStateException("redis down"));

        assertNull(cache.get("admin"));
    }

    @Test
    void putIfAbsent_usesSnapshotStoreCompareAndSet() throws Exception {
        cache.putIfAbsent(snapshot());

        verify(snapshotStore).putIfAbsent(eq("admin"), eq("admin"),
                eq(objectMapper.writeValueAsString(snapshot())));
    }

    @Test
    void put_whenWriteFails_deletesOldValue() throws Exception {
        org.mockito.Mockito.doThrow(new IllegalStateException("redis down"))
                .when(snapshotStore).put(eq("admin"), eq("admin"), any(String.class));

        cache.put(snapshot());

        verify(snapshotStore).delete("admin", List.of("admin"));
    }

    @Test
    void writeBatch_updatesActiveAndShadowThroughStore() {
        when(snapshotStore.putAll(eq("admin"), anyMap())).thenReturn(1);

        int written = cache.writeBatch(List.of(snapshot()));

        assertEquals(1, written);
        verify(snapshotStore).putAll(eq("admin"), any(Map.class));
        verify(snapshotStore, never()).writeBatchToShadow(any(), any(), anyMap());
    }

    @Test
    void writeBatchToShadow_usesSyncPath() {
        when(snapshotStore.writeBatchToShadow(eq("admin"), eq("task-1"), anyMap())).thenReturn(1);

        int written = cache.writeBatchToShadow("task-1", List.of(snapshot()));

        assertEquals(1, written);
        verify(snapshotStore).writeBatchToShadow(eq("admin"), eq("task-1"), anyMap());
    }

    private AdminLoginSnapshotCache.Snapshot snapshot() {
        SysUser user = new SysUser();
        user.setUsername("admin");
        user.setId(1L);
        user.setPassword("newpass");
        user.setRole("admin");
        user.setStatus(1);
        user.setRoleId(7L);
        user.setOrgId(9L);
        user.setRealName("管理员");
        user.setMustChangePassword(0);
        return AdminLoginSnapshotCache.snapshotOf(user);
    }
}
