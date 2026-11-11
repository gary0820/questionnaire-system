package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.guizhou.survey.auth.api.dto.SysUserCreateRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserUpdateRequestDTO;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.auth.service.impl.SysUserServiceImpl;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 后台账号的提权防护、密码加密与「停用不许停自己」。
 *
 * @author auth @since 2026-11-02
 */
@ExtendWith(MockitoExtension.class)
class SysUserServiceImplTest {

    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private SessionRevoker sessionRevoker;
    @Mock
    private com.guizhou.survey.auth.service.OrgScopeService orgScopeService;
    @Mock
    private com.guizhou.survey.auth.mapper.SysOrgMapper orgMapper;
    @Spy
    private com.guizhou.survey.auth.support.InitialPasswordPolicy initialPasswordPolicy =
            new com.guizhou.survey.auth.support.InitialPasswordPolicy();

    @InjectMocks
    private SysUserServiceImpl service;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), SysUser.class);
    }

    @BeforeEach
    void loginAsAdmin() {
        UserContext.set(LoginUser.builder().userId(1L).username("admin").role(Roles.ADMIN).build());
    }

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    private static SysUserCreateRequestDTO createDto() {
        SysUserCreateRequestDTO dto = new SysUserCreateRequestDTO();
        dto.setUsername("viewer01");
        dto.setPassword("plain123");
        dto.setRealName("李督导");
        dto.setRole(Roles.VIEWER);
        return dto;
    }

    @Test
    void create_rejectsNonAdmin() {
        // viewer 若能建账号，等于可以给自己造一个 admin —— 提权不需要任何漏洞利用
        UserContext.set(LoginUser.builder().userId(2L).role(Roles.VIEWER).build());

        BizException ex = assertThrows(BizException.class, () -> service.create(createDto()));

        assertTrue(ex.getMessage().contains("只读账号"));
        verify(sysUserMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void create_rejectsDuplicateUsername() {
        when(sysUserMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> service.create(createDto()));

        assertTrue(ex.getMessage().contains("登录名已存在"));
        verify(sysUserMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void create_encryptsPasswordBeforeInsert() {
        // sys_user 的密码列是 BCrypt 密文，与 exam_user 的懒加密不同，必须入库前加密
        when(sysUserMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("plain123")).thenReturn("$2a$10$fakehashfakehashfakehashfakehashfakehashfakehashfak");

        service.create(createDto());

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(sysUserMapper).insert(captor.capture());
        SysUser saved = captor.getValue();
        assertNotEquals("plain123", saved.getPassword());
        assertTrue(saved.getPassword().startsWith("$2a$"));
        assertEquals(Roles.VIEWER, saved.getRole());
        // 新账号默认启用
        assertEquals(1, saved.getStatus());
        assertEquals(0, saved.getMustChangePassword());
    }

    @Test
    void updateStatus_rejectsDeactivatingSelf() {
        // 把自己的账号停掉等于把自己锁在门外，只能进库改回来
        BizException ex = assertThrows(BizException.class, () -> service.updateStatus(1L, 0));

        assertTrue(ex.getMessage().contains("不能停用当前登录的账号"));
        verify(sysUserMapper, never()).update(isNull(), any());
    }

    @Test
    void updateStatus_rejectsIllegalStatus() {
        BizException ex = assertThrows(BizException.class, () -> service.updateStatus(2L, 5));

        assertTrue(ex.getMessage().contains("状态只能是"));
        verify(sysUserMapper, never()).update(isNull(), any());
    }

    @Test
    void updateStatus_revokesSessionsWhenDisabled() {
        // 网关只读 Redis 不查库：不删会话，旧 token 在过期前照样能进管理端
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);

        service.updateStatus(2L, 0);

        verify(sysUserMapper).update(isNull(), any());
        verify(sessionRevoker).revokeAdminSessions(2L);
    }

    @Test
    void updateRoleRevokesExistingSessions() {
        SysUser existing = new SysUser();
        existing.setId(2L);
        existing.setRole(Roles.ADMIN);
        when(sysUserMapper.selectById(2L)).thenReturn(existing);
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);
        SysUserUpdateRequestDTO dto = new SysUserUpdateRequestDTO();
        dto.setRealName("只读账号");
        dto.setRole(Roles.VIEWER);

        service.update(2L, dto);

        verify(sessionRevoker).revokeAdminSessions(2L);
    }

    @Test
    void resetPasswordRevokesExistingSessions() {
        when(passwordEncoder.encode("newpass123")).thenReturn("$2a$10$newhash");
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);

        service.resetPassword(2L, "newpass123");

        verify(sessionRevoker).revokeAdminSessions(2L);
    }

    @Test
    void createRejectsOccupiedOrgBeforeWriting() {
        SysUserCreateRequestDTO dto = createDto();
        dto.setOrgId(10L);
        when(sysUserMapper.selectCount(any())).thenReturn(0L, 1L);
        BizException ex = assertThrows(BizException.class, () -> service.create(dto));
        assertTrue(ex.getMessage().contains("该机构已分配账号"));
        verify(sysUserMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void updateRejectsOccupiedOrgWithoutChangingAccountOrSessions() {
        stubViewer(10L);
        when(sysUserMapper.selectCount(any())).thenReturn(1L);
        BizException ex = assertThrows(BizException.class, () -> service.update(2L, viewerUpdate(20L)));
        assertTrue(ex.getMessage().contains("该机构已分配账号"));
        verify(sysUserMapper, never()).update(isNull(), any());
        verify(sessionRevoker, never()).revokeAdminSessions(any());
    }

    @Test
    void concurrentOrgConflictIsBusinessErrorAndDoesNotRevokeSessions() {
        stubViewer(10L);
        when(sysUserMapper.update(isNull(), any())).thenThrow(new DuplicateKeyException("uk_sys_user_org_id"));
        BizException ex = assertThrows(BizException.class, () -> service.update(2L, viewerUpdate(20L)));
        assertTrue(ex.getMessage().contains("该机构已分配账号"));
        verify(sessionRevoker, never()).revokeAdminSessions(any());
    }

    @Test
    void editingSameOrgExcludesCurrentAccountAndKeepsSessions() {
        stubViewer(10L);
        when(sysUserMapper.selectCount(any())).thenAnswer(call -> {
            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser> query = call.getArgument(0);
            assertTrue(query.getSqlSegment().contains("id <>"));
            assertTrue(query.getParamNameValuePairs().containsValue(2L));
            assertTrue(query.getParamNameValuePairs().containsValue(10L));
            return 0L;
        });
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);
        service.update(2L, viewerUpdate(10L));
        verify(sessionRevoker, never()).revokeAdminSessions(any());
    }

    @Test
    void successfulOrgChangeStillRevokesOldSessions() {
        stubViewer(10L);
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);
        service.update(2L, viewerUpdate(20L));
        verify(sessionRevoker).revokeAdminSessions(2L);
    }

    private void stubViewer(Long orgId) {
        SysUser existing = new SysUser();
        existing.setId(2L);
        existing.setRole(Roles.VIEWER);
        existing.setOrgId(orgId);
        when(sysUserMapper.selectById(2L)).thenReturn(existing);
    }

    private SysUserUpdateRequestDTO viewerUpdate(Long orgId) {
        SysUserUpdateRequestDTO dto = new SysUserUpdateRequestDTO();
        dto.setRealName("只读账号");
        dto.setRole(Roles.VIEWER);
        dto.setOrgId(orgId);
        return dto;
    }
}
