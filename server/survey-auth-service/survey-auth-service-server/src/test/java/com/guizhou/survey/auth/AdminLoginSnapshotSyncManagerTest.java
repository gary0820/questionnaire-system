package com.guizhou.survey.auth;

import com.guizhou.survey.auth.api.vo.LoginSyncTaskStatus;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.support.AdminLoginSnapshotCache;
import com.guizhou.survey.auth.support.AdminLoginSnapshotSyncManager;
import com.guizhou.survey.auth.support.LoginSnapshotSyncTaskStore;
import com.guizhou.survey.auth.support.LoginSnapshotTaskExecutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminLoginSnapshotSyncManagerTest {

    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private AdminLoginSnapshotCache snapshotCache;
    @Mock
    private LoginSnapshotSyncTaskStore taskStore;
    @Mock
    private LoginSnapshotTaskExecutor taskExecutor;

    @InjectMocks
    private AdminLoginSnapshotSyncManager manager;

    @Test
    void start_runsSyncInBackgroundAndReportsSuccess() {
        LoginSyncTaskVO task = task("admin-task");
        when(taskStore.begin("admin")).thenReturn(new LoginSnapshotSyncTaskStore.StartResult(task, true));
        when(taskStore.find("admin", "admin-task")).thenReturn(task);
        when(sysUserMapper.selectCount(isNull())).thenReturn(2L);
        when(sysUserMapper.selectList(any())).thenReturn(List.of(user(1L), user(2L)));
        when(snapshotCache.writeBatchToShadow(eq("admin-task"), any())).thenReturn(2);
        when(snapshotCache.finishSync("admin-task")).thenReturn(true);

        Runnable background = captureBackground();
        LoginSyncTaskVO submitted = manager.start();

        assertEquals(LoginSyncTaskStatus.PENDING, submitted.getStatus());
        background.run();

        verify(snapshotCache).beginSync("admin-task");
        assertEquals(LoginSyncTaskStatus.SUCCESS, task.getStatus());
        assertEquals(2L, task.getScanned());
        assertEquals(2L, task.getCached());
        assertEquals(100, task.getProgress());
        assertTrue(task.getTrusted());
        verify(taskStore).finish("admin", task);
    }

    @Test
    void start_syncsAllAccountsAcrossMultipleBatches() {
        LoginSyncTaskVO task = task("admin-task-all");
        when(taskStore.begin("admin")).thenReturn(new LoginSnapshotSyncTaskStore.StartResult(task, true));
        when(taskStore.find("admin", "admin-task-all")).thenReturn(task);
        when(sysUserMapper.selectCount(isNull())).thenReturn(5001L);

        List<SysUser> firstBatch = new ArrayList<>(5000);
        for (long id = 1L; id <= 5000L; id++) {
            SysUser user = user(id);
            user.setStatus(id % 2 == 0 ? 0 : 1);
            user.setRoleId(id % 3 + 1);
            firstBatch.add(user);
        }
        when(sysUserMapper.selectList(any())).thenReturn(firstBatch, List.of(user(5001L)));
        when(snapshotCache.writeBatchToShadow(eq("admin-task-all"), any())).thenReturn(5000, 1);
        when(snapshotCache.finishSync("admin-task-all")).thenReturn(true);

        Runnable background = captureBackground();
        manager.start();
        background.run();

        assertEquals(LoginSyncTaskStatus.SUCCESS, task.getStatus());
        assertEquals(5001L, task.getScanned());
        assertEquals(5001L, task.getCached());
        assertEquals("全部后台账号同步完成", task.getMessage());
        assertTrue(task.getTrusted());
    }

    @Test
    void start_whenShadowWriteIncomplete_marksFailedWithoutSwapping() {
        LoginSyncTaskVO task = task("admin-task-failed");
        when(taskStore.begin("admin")).thenReturn(new LoginSnapshotSyncTaskStore.StartResult(task, true));
        when(taskStore.find("admin", "admin-task-failed")).thenReturn(task);
        when(sysUserMapper.selectCount(isNull())).thenReturn(2L);
        when(sysUserMapper.selectList(any())).thenReturn(List.of(user(1L), user(2L)));
        when(snapshotCache.writeBatchToShadow(eq("admin-task-failed"), any())).thenReturn(1);

        Runnable background = captureBackground();
        manager.start();
        background.run();

        assertEquals(LoginSyncTaskStatus.FAILED, task.getStatus());
        assertFalse(task.getTrusted());
        verify(snapshotCache, never()).finishSync("admin-task-failed");
    }

    @Test
    void taskFailure_doesNotExposeDatabaseException() {
        LoginSyncTaskVO task = task("admin-task-error");
        when(taskStore.begin("admin")).thenReturn(new LoginSnapshotSyncTaskStore.StartResult(task, true));
        when(taskStore.find("admin", "admin-task-error")).thenReturn(task);
        when(sysUserMapper.selectCount(isNull())).thenThrow(new RuntimeException("SQL: select secret from users"));
        Runnable background = captureBackground();

        manager.start();
        background.run();

        assertEquals(LoginSyncTaskStatus.FAILED, task.getStatus());
        assertEquals("同步失败，请重新执行；登录会回查数据库", task.getMessage());
        verify(taskStore).finish("admin", task);
    }

    private Runnable captureBackground() {
        final Runnable[] background = new Runnable[1];
        doAnswer(invocation -> {
            background[0] = invocation.getArgument(0);
            return null;
        }).when(taskExecutor).execute(any(Runnable.class));
        return () -> background[0].run();
    }

    private LoginSyncTaskVO task(String taskId) {
        LoginSyncTaskVO task = new LoginSyncTaskVO();
        task.setTaskId(taskId);
        task.setStatus(LoginSyncTaskStatus.PENDING);
        task.setTotal(0L);
        task.setScanned(0L);
        task.setCached(0L);
        task.setProgress(0);
        return task;
    }

    private SysUser user(Long id) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername("admin" + id);
        user.setPassword("password");
        user.setRole("admin");
        user.setStatus(1);
        user.setRoleId(2L);
        user.setOrgId(3L);
        user.setMustChangePassword(0);
        return user;
    }
}
