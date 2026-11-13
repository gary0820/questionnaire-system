package com.guizhou.survey.auth.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShadowHashSnapshotStoreTest {

    private static final String ACTIVE = "survey:auth:{login-snapshot}:admin:active";
    private static final String POINTER = "survey:auth:{login-snapshot}:admin:sync-pointer";
    private static final String SHADOW = "survey:auth:{login-snapshot}:admin:shadow";
    private static final String TOMBSTONE = "survey:auth:{login-snapshot}:admin:shadow-deleted";

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> values;

    private ShadowHashSnapshotStore store;

    @BeforeEach
    void setUp() {
        store = new ShadowHashSnapshotStore(redis);
    }

    @Test
    void putAtomicallyChecksPointerAndUpdatesActiveWithShadow() {
        store.put("admin", "admin", "{}");

        verify(redis).execute(any(), eq(List.of(ACTIVE, POINTER, SHADOW, TOMBSTONE)),
                eq("admin"), eq("{}"));
    }

    @Test
    void putIfAbsentUsesAtomicHsetnxScript() {
        store.putIfAbsent("admin", "admin", "{}");

        verify(redis).execute(any(), eq(List.of(ACTIVE, POINTER, SHADOW, TOMBSTONE)),
                eq("admin"), eq("{}"));
    }

    @Test
    void deleteWritesTombstoneInSameAtomicOperation() {
        store.delete("admin", List.of("admin"));

        verify(redis).execute(any(), eq(List.of(ACTIVE, POINTER, SHADOW, TOMBSTONE)),
                eq("admin"));
    }

    @Test
    void beginSyncClearsShadowBeforePublishingPointer() {
        when(redis.opsForValue()).thenReturn(values);

        store.beginSync("admin", "task-1");

        verify(redis).delete(List.of(SHADOW, TOMBSTONE));
        verify(values).set(POINTER, "task-1");
    }

    @Test
    void invalidateDeletesActiveAndCurrentShadow() {
        store.invalidate("admin");

        verify(redis).execute(any(), eq(List.of(POINTER, ACTIVE, SHADOW, TOMBSTONE)));
    }
}
