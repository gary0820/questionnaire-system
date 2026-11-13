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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
        when(snapshotCache.writeBatch(any())).thenReturn(2);
        when(snapshotCache.clear()).thenReturn(true);

        final Runnable[] background = new Runnable[1];
        doAnswer(invocation -> {
            background[0] = invocation.getArgument(0);
            return null;
        }).when(taskExecutor).execute(any(Runnable.class));

        LoginSyncTaskVO submitted = manager.start();

        assertEquals(LoginSyncTaskStatus.PENDING, submitted.getStatus());
        verify(snapshotCache, never()).clear();
        background[0].run();

        assertEquals(LoginSyncTaskStatus.SUCCESS, task.getStatus());
        assertEquals(2L, task.getScanned());
        assertEquals(2L, task.getCached());
        assertEquals(100, task.getProgress());
        assertTrue(task.getTrusted());
        verify(snapshotCache).clear();
        verify(taskStore).finish("admin", task);
    }

    @Test
    void start_whenOldCacheCannotBeCleared_marksFailedWithoutWritingNewValues() {
        LoginSyncTaskVO task = task("admin-task-clear-failed");
        when(taskStore.begin("admin")).thenReturn(new LoginSnapshotSyncTaskStore.StartResult(task, true));
        when(taskStore.find("admin", "admin-task-clear-failed")).thenReturn(task);
        when(sysUserMapper.selectCount(isNull())).thenReturn(1L);
        when(snapshotCache.clear()).thenReturn(false);
        final Runnable[] background = new Runnable[1];
        doAnswer(invocation -> {
            background[0] = invocation.getArgument(0);
            return null;
        }).when(taskExecutor).execute(any(Runnable.class));

        manager.start();
        background[0].run();

        assertEquals(LoginSyncTaskStatus.FAILED, task.getStatus());
        assertFalse(task.getTrusted());
        verify(snapshotCache, never()).writeBatch(any());
    }

    @Test
    void start_whenCacheWriteIncomplete_marksFailedAndLoginStillFallsBack() {
        LoginSyncTaskVO task = task("admin-task-failed");
        when(taskStore.begin("admin")).thenReturn(new LoginSnapshotSyncTaskStore.StartResult(task, true));
        when(taskStore.find("admin", "admin-task-failed")).thenReturn(task);
        when(sysUserMapper.selectCount(isNull())).thenReturn(2L);
        when(sysUserMapper.selectList(any())).thenReturn(List.of(user(1L), user(2L)));
        when(snapshotCache.writeBatch(any())).thenReturn(1);
        when(snapshotCache.clear()).thenReturn(true);
        final Runnable[] background = new Runnable[1];
        doAnswer(invocation -> {
            background[0] = invocation.getArgument(0);
            return null;
        }).when(taskExecutor).execute(any(Runnable.class));

        manager.start();
        background[0].run();

        assertEquals(LoginSyncTaskStatus.FAILED, task.getStatus());
        assertFalse(task.getTrusted());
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
        user.setStatus(1);
        user.setRoleId(2L);
        user.setOrgId(3L);
        user.setMustChangePassword(0);
        return user;
    }
}
