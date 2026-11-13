package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.AdminLoginRequestDTO;
import com.guizhou.survey.auth.api.dto.OwnPasswordRequestDTO;
import com.guizhou.survey.auth.api.vo.LoginVO;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.auth.service.impl.AdminAuthServiceImpl;
import com.guizhou.survey.auth.support.AdminLoginSnapshotCache;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.auth.support.InitialPasswordPolicy;
import com.guizhou.survey.auth.support.PasswordVerifier;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.JwtUtils;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskExecutor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAuthServiceImplTest {

    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private PasswordVerifier passwordVerifier;
    @Mock
    private JwtUtils jwtUtils;
    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private OrgScopeService orgScopeService;
    @Mock
    private RbacService rbacService;
    @Mock
    private SessionRevoker sessionRevoker;
    @Mock
    private AdminLoginSnapshotCache adminLoginSnapshotCache;
    @Mock
    private AfterCommitExecutor afterCommitExecutor;

    private AdminAuthServiceImpl service;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), SysUser.class);
    }

    @BeforeEach
    void setUp() {
        service = new AdminAuthServiceImpl(sysUserMapper, passwordVerifier, jwtUtils, redis,
                new ObjectMapper(), orgScopeService, rbacService, sessionRevoker,
                new InitialPasswordPolicy(), adminLoginSnapshotCache, afterCommitExecutor);
        ReflectionTestUtils.setField(service, "adminLoginAuditExecutor",
                (TaskExecutor) Runnable::run);
        org.mockito.Mockito.lenient().when(redis.opsForValue()).thenReturn(valueOperations);
        org.mockito.Mockito.lenient().when(jwtUtils.generate(any(), any(), any())).thenReturn("token");
        org.mockito.Mockito.lenient().when(jwtUtils.getExpireMillis()).thenReturn(60_000L);
        SysRole role = role();
        org.mockito.Mockito.lenient().when(rbacService.requireEnabledRole(2L)).thenReturn(role);
        org.mockito.Mockito.lenient().when(rbacService.permissions(role)).thenReturn(List.of());
        org.mockito.Mockito.lenient().when(rbacService.menuTreeForRole(role)).thenReturn(List.of());
        org.mockito.Mockito.lenient().doAnswer(invocation -> {
            invocation.<Runnable>getArgument(0).run();
            return null;
        }).when(afterCommitExecutor).execute(any(Runnable.class));
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    void login_cacheHit_doesNotQuerySysUser() {
        when(adminLoginSnapshotCache.get("admin")).thenReturn(snapshot("admin123"));
        when(passwordVerifier.matches("admin123", "admin123")).thenReturn(true);

        LoginVO result = service.login(loginRequest("admin", "admin123"));

        assertEquals("token", result.getToken());
        verify(sysUserMapper, never()).selectOne(any());
    }

    @Test
    void login_cacheHit_preservesViewerRole() {
        AdminLoginSnapshotCache.Snapshot viewer = new AdminLoginSnapshotCache.Snapshot(
                "viewer", 1L, "viewer123", Roles.VIEWER, 1, 2L, 3L, "查看员", 0);
        when(adminLoginSnapshotCache.get("viewer")).thenReturn(viewer);
        when(passwordVerifier.matches("viewer123", "viewer123")).thenReturn(true);

        LoginVO result = service.login(loginRequest("viewer", "viewer123"));

        assertEquals(Roles.VIEWER, result.getRole());
        verify(jwtUtils).generate(1L, "viewer", Roles.VIEWER);
    }

    @Test
    void login_cacheMiss_queriesDatabaseAndBackfills() {
        SysUser dbUser = user("admin123");
        when(adminLoginSnapshotCache.get("admin")).thenReturn(null);
        when(sysUserMapper.selectOne(any())).thenReturn(dbUser);
        when(passwordVerifier.matches("admin123", "admin123")).thenReturn(true);

        LoginVO result = service.login(loginRequest("admin", "admin123"));

        assertEquals("token", result.getToken());
        verify(adminLoginSnapshotCache).putIfAbsent(
                argThat(snapshot -> "admin".equals(snapshot.getUsername())
                        && "admin123".equals(snapshot.getPassword())));
    }

    @Test
    void login_legacyHashSuccess_writesPlaintextBackToCache() {
        String legacyHash = "$2a$10$" + "B".repeat(53);
        when(adminLoginSnapshotCache.get("admin")).thenReturn(snapshot(legacyHash));
        when(passwordVerifier.matches("admin123", legacyHash)).thenReturn(true);
        when(passwordVerifier.isLegacyHash(legacyHash)).thenReturn(true);
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);

        service.login(loginRequest("admin", "admin123"));

        verify(sysUserMapper, org.mockito.Mockito.times(2)).update(isNull(), any());
        verify(adminLoginSnapshotCache).put(
                argThat(snapshot -> "admin123".equals(snapshot.getPassword())));
    }

    @Test
    void changePassword_updatesCacheBeforeRevokingOldSessions() {
        UserContext.set(LoginUser.builder().userId(1L).username("admin").role(Roles.ADMIN).build());
        SysUser dbUser = user("oldpass");
        when(sysUserMapper.selectById(1L)).thenReturn(dbUser);
        when(passwordVerifier.matches("oldpass", "oldpass")).thenReturn(true);
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);
        OwnPasswordRequestDTO dto = new OwnPasswordRequestDTO();
        dto.setOldPassword("oldpass");
        dto.setNewPassword("newpass123");

        service.changePassword(dto);

        verify(adminLoginSnapshotCache).put(
                argThat(snapshot -> "newpass123".equals(snapshot.getPassword())));
        verify(sessionRevoker).revokeAdminSessions(1L);
        verify(sysUserMapper).update(isNull(), any());
    }

    private AdminLoginRequestDTO loginRequest(String username, String password) {
        AdminLoginRequestDTO request = new AdminLoginRequestDTO();
        request.setUsername(username);
        request.setPassword(password);
        return request;
    }

    private AdminLoginSnapshotCache.Snapshot snapshot(String password) {
        return new AdminLoginSnapshotCache.Snapshot("admin", 1L, password, Roles.ADMIN, 1, 2L,
                3L, "管理员", 0);
    }

    private SysUser user(String password) {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("admin");
        user.setPassword(password);
        user.setStatus(1);
        user.setRole(Roles.ADMIN);
        user.setRoleId(2L);
        user.setOrgId(3L);
        user.setRealName("管理员");
        user.setMustChangePassword(0);
        return user;
    }

    private SysRole role() {
        SysRole role = new SysRole();
        role.setId(2L);
        role.setRoleKey("admin");
        role.setRoleName("管理员");
        role.setDataScope(DataScope.ALL.getCode());
        role.setSuperAdmin(0);
        role.setStatus(1);
        return role;
    }
}
