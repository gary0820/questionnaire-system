package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskStatus;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 同步任务锁与 Redis 状态存储。 */
@ExtendWith(MockitoExtension.class)
class LoginSnapshotSyncTaskStoreTest {

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private ObjectMapper objectMapper;
    @InjectMocks
    private LoginSnapshotSyncTaskStore store;

    @Test
    void begin_acquiresLockAndCreatesPendingTask() throws Exception {
        when(redis.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        LoginSnapshotSyncTaskStore.StartResult result = store.begin("exam");

        assertTrue(result.started());
        assertEquals(LoginSyncTaskStatus.PENDING, result.task().getStatus());
        verify(valueOperations).set(startsWith("survey:auth:login-snapshot:exam:sync-task:"), eq("{}"), any(Duration.class));
        verify(valueOperations).setIfAbsent(eq("survey:auth:login-snapshot:exam:sync-lock"),
                anyString(), any(Duration.class));
    }

    @Test
    void begin_whenLockAlreadyHeld_returnsRunningTask() throws Exception {
        LoginSyncTaskVO running = new LoginSyncTaskVO();
        running.setTaskId("active-task");
        running.setStatus(LoginSyncTaskStatus.RUNNING);
        when(redis.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);
        when(valueOperations.get(anyString())).thenReturn("active-task", "{\"status\":\"RUNNING\"}");
        when(objectMapper.readValue(anyString(), eq(LoginSyncTaskVO.class))).thenReturn(running);

        LoginSnapshotSyncTaskStore.StartResult result = store.begin("exam");

        assertFalse(result.started());
        assertEquals("active-task", result.task().getTaskId());
    }
}
