package com.guizhou.survey.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskStatus;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.support.LoginSnapshotCache;
import com.guizhou.survey.auth.support.LoginSnapshotSyncManager;
import com.guizhou.survey.auth.support.LoginSnapshotSyncTaskStore;
import com.guizhou.survey.auth.support.LoginSnapshotTaskExecutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 登录快照异步任务：提交立即返回，实际同步由后台 Runnable 完成。 */
@ExtendWith(MockitoExtension.class)
class LoginSnapshotSyncManagerTest {

    @Mock
    private ExamUserMapper examUserMapper;
    @Mock
    private ExamRoleMapper examRoleMapper;
    @Mock
    private LoginSnapshotCache loginSnapshotCache;
    @Mock
    private LoginSnapshotSyncTaskStore taskStore;
    @Mock
    private LoginSnapshotTaskExecutor taskExecutor;
    @InjectMocks
    private LoginSnapshotSyncManager manager;

    @Test
    void start_returnsImmediatelyAndRunsSyncInBackground() {
        LoginSyncTaskVO task = pendingTask("task-1");
        when(taskStore.begin("exam")).thenReturn(new LoginSnapshotSyncTaskStore.StartResult(task, true));
        when(taskStore.find("exam", "task-1")).thenReturn(task);
        when(examUserMapper.selectCount(isNull())).thenReturn(2L);
        when(examRoleMapper.selectList(isNull())).thenReturn(List.of(role()));
        when(examUserMapper.selectList(any())).thenReturn(List.of(user(11L), user(22L)));
        when(loginSnapshotCache.writeBatchToShadow(eq("task-1"), any())).thenReturn(2);
        when(loginSnapshotCache.finishSync("task-1", 2L)).thenReturn(true);

        final Runnable[] background = new Runnable[1];
        doAnswer(invocation -> {
            background[0] = invocation.getArgument(0);
            return null;
        }).when(taskExecutor).execute(any(Runnable.class));

        LoginSyncTaskVO submitted = manager.start();

        assertEquals(LoginSyncTaskStatus.PENDING, submitted.getStatus());
        verify(loginSnapshotCache, never()).writeBatchToShadow(any(), any());

        background[0].run();

        assertEquals(LoginSyncTaskStatus.SUCCESS, task.getStatus());
        assertEquals(2L, task.getScanned());
        assertEquals(2L, task.getCached());
        assertEquals(100, task.getProgress());
        assertTrue(task.getTrusted());
        verify(loginSnapshotCache).beginSync("task-1");
        verify(taskStore).finish("exam", task);
    }

    @Test
    void start_whenTaskAlreadyRunning_returnsExistingTaskWithoutSchedulingAnother() {
        LoginSyncTaskVO running = pendingTask("task-running");
        running.setStatus(LoginSyncTaskStatus.RUNNING);
        when(taskStore.begin("exam")).thenReturn(new LoginSnapshotSyncTaskStore.StartResult(running, false));

        LoginSyncTaskVO result = manager.start();

        assertSame(running, result);
        verifyNoInteractions(taskExecutor);
    }

    @Test
    void taskFailure_doesNotExposeDatabaseException() {
        LoginSyncTaskVO task = pendingTask("task-error");
        when(taskStore.begin("exam")).thenReturn(new LoginSnapshotSyncTaskStore.StartResult(task, true));
        when(taskStore.find("exam", "task-error")).thenReturn(task);
        when(examUserMapper.selectCount(isNull())).thenThrow(new RuntimeException("SQL: select secret from users"));
        final Runnable[] background = new Runnable[1];
        doAnswer(invocation -> { background[0] = invocation.getArgument(0); return null; })
                .when(taskExecutor).execute(any(Runnable.class));

        manager.start();
        background[0].run();

        assertEquals(LoginSyncTaskStatus.FAILED, task.getStatus());
        assertEquals("同步失败，请重新执行；登录会回查数据库", task.getMessage());
        verify(taskStore).finish("exam", task);
    }

    @Test
    void taskState_canRoundTripThroughRedisJson() throws Exception {
        LoginSyncTaskVO task = pendingTask("task-json");
        task.setStatus(LoginSyncTaskStatus.RUNNING);
        ObjectMapper objectMapper = new ObjectMapper();

        LoginSyncTaskVO copy = objectMapper.readValue(
                objectMapper.writeValueAsString(task), LoginSyncTaskVO.class);

        assertEquals("task-json", copy.getTaskId());
        assertEquals(LoginSyncTaskStatus.RUNNING, copy.getStatus());
    }

    private LoginSyncTaskVO pendingTask(String taskId) {
        LoginSyncTaskVO task = new LoginSyncTaskVO();
        task.setTaskId(taskId);
        task.setStatus(LoginSyncTaskStatus.PENDING);
        task.setTotal(0L);
        task.setScanned(0L);
        task.setCached(0L);
        task.setProgress(0);
        return task;
    }

    private ExamUser user(Long id) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername("stu" + id);
        user.setPassword("123456");
        user.setStatus(1);
        user.setRoleId(1);
        return user;
    }

    private ExamRole role() {
        ExamRole role = new ExamRole();
        role.setId(1);
        role.setCode("student_primary");
        role.setName("小学学生");
        role.setStatus(1);
        return role;
    }
}
