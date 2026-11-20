package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.auth.api.dto.SysUserImportRowDTO;
import com.guizhou.survey.auth.api.dto.SysUserPageRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserUpdateRequestDTO;
import com.guizhou.survey.auth.api.vo.SysUserImportResultVO;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.auth.support.AdminLoginSnapshotCache;
import com.guizhou.survey.auth.support.AdminLoginSnapshotSyncManager;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.auth.service.impl.SysUserServiceImpl;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.common.auth.PermissionCodes;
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
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 后台账号的提权防护、明文密码与「停用不许停自己」。
 *
 * @author auth @since 2026-11-02
 */
@ExtendWith(MockitoExtension.class)
class SysUserServiceImplTest {

    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private SessionRevoker sessionRevoker;
    @Mock
    private com.guizhou.survey.auth.service.OrgScopeService orgScopeService;
    @Mock
    private com.guizhou.survey.auth.service.OrgCatalogService orgCatalog;
    @Mock
    private RbacService rbacService;
    @Mock
    private AdminLoginSnapshotCache adminLoginSnapshotCache;
    @Mock
    private AdminLoginSnapshotSyncManager adminLoginSnapshotSyncManager;
    @Mock
    private AfterCommitExecutor afterCommitExecutor;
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
        UserContext.set(LoginUser.builder().userId(1L).username("admin").role(Roles.ADMIN)
                .superAdmin(true).permissions(java.util.List.of(PermissionCodes.ALL)).build());
        org.mockito.Mockito.lenient().when(rbacService.requireEnabledRole(any()))
                .thenAnswer(call -> role((Long) call.getArgument(0), 4));
        lenient().doAnswer(invocation -> {
            invocation.<Runnable>getArgument(0).run();
            return null;
        }).when(afterCommitExecutor).execute(any(Runnable.class));
    }

    @AfterEach
    void clearContext() {
        UserContext.clear();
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
        SysUser existing = new SysUser();
        existing.setId(2L);
        existing.setUsername("viewer");
        existing.setRole(Roles.ADMIN);
        existing.setRoleId(2L);
        existing.setStatus(1);
        when(sysUserMapper.selectById(2L)).thenReturn(existing);
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);

        service.updateStatus(2L, 0);

        verify(sysUserMapper).update(isNull(), any());
        verify(adminLoginSnapshotCache).put(argThat(snapshot -> snapshot.getStatus() == 0));
        verify(sessionRevoker).revokeAdminSessions(2L);
    }

    @Test
    void updateRoleRevokesExistingSessions() {
        SysUser existing = new SysUser();
        existing.setId(2L);
        existing.setRole(Roles.ADMIN);
        existing.setRoleId(2L);
        when(sysUserMapper.selectById(2L)).thenReturn(existing);
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);
        SysUserUpdateRequestDTO dto = new SysUserUpdateRequestDTO();
        dto.setRealName("只读账号");
        dto.setRoleId(3L);
        dto.setOrgId(10L);
        when(rbacService.requireEnabledRole(3L)).thenReturn(role(3L, 4));

        service.update(2L, dto);

        verify(sessionRevoker).revokeAdminSessions(2L);
    }

    @Test
    void resetPasswordRevokesExistingSessions() {
        SysUser existing = new SysUser();
        existing.setId(2L);
        existing.setUsername("viewer");
        existing.setPassword("oldpass");
        existing.setRole(Roles.ADMIN);
        existing.setRoleId(2L);
        existing.setStatus(1);
        when(sysUserMapper.selectById(2L)).thenReturn(existing);
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);

        service.resetPassword(2L, "newpass123");

        ArgumentCaptor<LambdaUpdateWrapper<SysUser>> updateCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(sysUserMapper).update(isNull(), updateCaptor.capture());
        assertTrue(updateCaptor.getValue().getParamNameValuePairs().containsValue("newpass123"));
        verify(sessionRevoker).revokeAdminSessions(2L);
    }

    @Test
    void resetPassword_cachesNewPlaintextAfterDatabaseUpdate() {
        SysUser existing = new SysUser();
        existing.setId(2L);
        existing.setUsername("viewer");
        existing.setPassword("oldpass");
        existing.setStatus(1);
        existing.setRoleId(2L);
        when(sysUserMapper.selectById(2L)).thenReturn(existing);
        when(sysUserMapper.update(isNull(), any())).thenReturn(1);

        service.resetPassword(2L, "newpass123");

        verify(adminLoginSnapshotCache).put(argThat(snapshot ->
                "viewer".equals(snapshot.getUsername())
                        && "newpass123".equals(snapshot.getPassword())));
        verify(sessionRevoker).revokeAdminSessions(2L);
    }

    @Test
    void startLoginSnapshotSync_delegatesToAsyncManager() {
        com.guizhou.survey.auth.api.vo.LoginSyncTaskVO task =
                new com.guizhou.survey.auth.api.vo.LoginSyncTaskVO();
        task.setTaskId("task-1");
        when(adminLoginSnapshotSyncManager.start()).thenReturn(task);

        assertEquals("task-1", service.startLoginSnapshotSync().getTaskId());
        verify(adminLoginSnapshotSyncManager).start();
    }

    @Test
    void updateRejectsOccupiedOrgWithoutChangingAccountOrSessions() {
        stubViewer(10L);
        when(sysUserMapper.selectCount(any())).thenReturn(1L);
        BizException ex = assertThrows(BizException.class, () -> service.update(2L, viewerUpdate(20L)));
        assertTrue(ex.getMessage().contains("该机构已分配相同角色账号"));
        verify(sysUserMapper, never()).update(isNull(), any());
        verify(sessionRevoker, never()).revokeAdminSessions(any());
    }

    @Test
    void concurrentOrgConflictIsBusinessErrorAndDoesNotRevokeSessions() {
        stubViewer(10L);
        when(sysUserMapper.update(isNull(), any())).thenThrow(new DuplicateKeyException("uk_sys_user_org_id"));
        BizException ex = assertThrows(BizException.class, () -> service.update(2L, viewerUpdate(20L)));
        assertTrue(ex.getMessage().contains("该机构已分配相同角色账号"));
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

    @Test
    void batchDeleteRejectsCurrentAndSuperAdminAccounts() {
        BizException current = assertThrows(BizException.class,
                () -> service.batchDelete(java.util.List.of(1L)));
        assertTrue(current.getMessage().contains("当前登录账号"));

        SysUser superAdmin = new SysUser();
        superAdmin.setId(2L);
        superAdmin.setRoleId(1L);
        when(sysUserMapper.selectList(any())).thenReturn(java.util.List.of(superAdmin));
        SysRole role = role(1L, 1);
        role.setSuperAdmin(1);
        when(rbacService.findRole(1L)).thenReturn(role);

        BizException protectedAccount = assertThrows(BizException.class,
                () -> service.batchDelete(java.util.List.of(2L)));
        assertTrue(protectedAccount.getMessage().contains("超级管理员"));
        verify(sysUserMapper, never()).deleteBatchIds(any());
    }

    @Test
    void batchDeleteRemovesRegularAccountsAndRevokesSessions() {
        SysUser user = new SysUser();
        user.setId(2L);
        user.setUsername("viewer");
        user.setRoleId(2L);
        when(sysUserMapper.selectList(any())).thenReturn(java.util.List.of(user));
        when(rbacService.findRole(2L)).thenReturn(role(2L, 3));
        when(sysUserMapper.deleteBatchIds(any())).thenReturn(1);

        assertEquals(1, service.batchDelete(java.util.List.of(2L)));

        verify(sysUserMapper).deleteBatchIds(any());
        verify(adminLoginSnapshotCache).deleteAll(java.util.List.of("viewer"));
        verify(sessionRevoker).revokeAdminSessions(2L);
    }

    @Test
    void batchDeleteRejectsDefaultNormalAdmin() {
        SysUser defaultNormalAdmin = new SysUser();
        defaultNormalAdmin.setId(2L);
        defaultNormalAdmin.setUsername("6103634496");
        defaultNormalAdmin.setRoleId(998254657925762958L);
        when(sysUserMapper.selectList(any())).thenReturn(java.util.List.of(defaultNormalAdmin));

        BizException exception = assertThrows(BizException.class,
                () -> service.batchDelete(java.util.List.of(2L)));

        assertTrue(exception.getMessage().contains("默认普通管理员"));
        verify(sysUserMapper, never()).deleteBatchIds(any());
    }

    @Test
    void schoolAccountExportExcludesSuperAdministrator() {
        SysOrg province = organization(1L, null, "province", "贵州省");
        SysOrg city = organization(2L, 1L, "city", "贵阳市");
        SysOrg county = organization(3L, 2L, "county", "云岩区");
        SysOrg school = organization(4L, 3L, "school", "学校A");
        when(orgCatalog.listAll()).thenReturn(java.util.List.of(province, city, county, school));
        SysUser schoolUser = new SysUser();
        schoolUser.setId(2L);
        schoolUser.setOrgId(4L);
        schoolUser.setRoleId(3L);
        schoolUser.setUsername("ab12cd34ef");
        schoolUser.setStatus(1);
        SysUser admin = new SysUser();
        admin.setId(1L);
        admin.setRoleId(1L);
        admin.setOrgId(4L);
        admin.setUsername("admin");
        when(sysUserMapper.selectList(any())).thenReturn(java.util.List.of(schoolUser, admin));
        SysRole schoolRole = role(3L, 3);
        schoolRole.setRoleKey("school_admin");
        schoolRole.setRoleName("学校管理员");
        SysRole superRole = role(1L, 1);
        superRole.setSuperAdmin(1);
        when(rbacService.findRolesByIds(any())).thenReturn(java.util.Map.of(
                3L, schoolRole,
                1L, superRole));

        var rows = service.listSchoolAccountsForExport();

        assertEquals(1, rows.size());
        assertEquals("ab12cd34ef", rows.getFirst().getUsername());
        assertEquals("Aa123456", rows.getFirst().getDefaultPassword());
        verify(rbacService).findRolesByIds(any());
        verify(rbacService, never()).findRole(any());
    }

    @Test
    void cityAndCountyAccountExportsFilterByBoundOrganizationType() {
        SysOrg province = organization(1L, null, "province", "贵州省");
        SysOrg city = organization(2L, 1L, "city", "贵阳市");
        SysOrg county = organization(3L, 2L, "county", "云岩区");
        SysOrg school = organization(4L, 3L, "school", "学校A");
        when(orgCatalog.listAll()).thenReturn(java.util.List.of(province, city, county, school));

        SysUser cityUser = exportUser(5L, 2L, 5L, "city001", "张主任");
        SysUser countyUser = exportUser(6L, 3L, 6L, "county001", "李主任");
        SysUser superAdmin = exportUser(1L, 2L, 1L, "admin", "系统管理员");
        SysUser schoolUser = exportUser(7L, 4L, 3L, "school001", "王老师");
        when(sysUserMapper.selectList(any())).thenReturn(
                java.util.List.of(cityUser, countyUser, superAdmin, schoolUser));

        SysRole cityRole = role(5L, 4);
        cityRole.setRoleName("市管理员");
        SysRole countyRole = role(6L, 4);
        countyRole.setRoleName("区县管理员");
        SysRole superRole = role(1L, 1);
        superRole.setSuperAdmin(1);
        SysRole schoolRole = role(3L, 3);
        schoolRole.setRoleKey("school_admin");
        when(rbacService.findRolesByIds(any())).thenReturn(java.util.Map.of(
                5L, cityRole,
                6L, countyRole,
                1L, superRole,
                3L, schoolRole));

        var cityRows = service.listCityAccountsForExport();
        var countyRows = service.listCountyAccountsForExport();

        assertEquals(1, cityRows.size());
        assertEquals("贵阳市", cityRows.getFirst().getCity());
        assertEquals("贵阳市", cityRows.getFirst().getOrganization());
        assertEquals("市管理员", cityRows.getFirst().getRoleName());
        assertEquals(1, countyRows.size());
        assertEquals("贵阳市", countyRows.getFirst().getCity());
        assertEquals("云岩区", countyRows.getFirst().getCounty());
        assertEquals("云岩区", countyRows.getFirst().getOrganization());
        assertEquals("区县管理员", countyRows.getFirst().getRoleName());
    }

    @Test
    void pageClampsSizeAndReturnsGlobalAssignmentCount() {
        SysOrg province = organization(1L, null, "province", "贵州省");
        SysOrg city = organization(2L, 1L, "city", "贵阳市");
        SysOrg county = organization(3L, 2L, "county", "云岩区");
        SysOrg school = organization(4L, 3L, "school", "学校A");
        when(orgCatalog.listAll()).thenReturn(java.util.List.of(province, city, county, school));

        SysUser user = new SysUser();
        user.setId(2L);
        user.setOrgId(4L);
        user.setRoleId(3L);
        user.setUsername("ab12cd34ef");
        user.setRealName("张老师");
        user.setStatus(1);
        when(sysUserMapper.selectPage(any(Page.class), any())).thenAnswer(call -> {
            Page<SysUser> page = call.getArgument(0);
            page.setTotal(11);
            page.setRecords(java.util.List.of(user));
            return page;
        });
        when(sysUserMapper.selectList(any())).thenReturn(java.util.List.of(user));
        SysRole schoolRole = role(3L, 3);
        schoolRole.setRoleName("学校管理员");
        when(rbacService.findRolesByIds(any())).thenReturn(java.util.Map.of(3L, schoolRole));

        SysUserPageRequestDTO dto = new SysUserPageRequestDTO();
        dto.setPage(1);
        dto.setSize(999);
        dto.setOrgId(2L);
        var result = service.page(dto);

        assertEquals(11L, result.getTotal());
        assertEquals(1, result.getPage());
        assertEquals(100, result.getSize());
        assertEquals(1L, result.getAssignedSchoolCount());
        assertEquals(1, result.getList().size());
        assertEquals("学校管理员", result.getList().getFirst().getRoleName());

        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>>
                wrapperCaptor = ArgumentCaptor.forClass(
                        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class);
        verify(sysUserMapper).selectPage(any(Page.class), wrapperCaptor.capture());
        assertTrue(wrapperCaptor.getValue().getSqlSegment().contains("org_id"));
        java.util.Set<Long> scopedOrgIds = new java.util.HashSet<>();
        for (Object value : wrapperCaptor.getValue().getParamNameValuePairs().values()) {
            if (value instanceof Long id) {
                scopedOrgIds.add(id);
            } else if (value instanceof java.util.Collection<?> values) {
                values.stream().filter(Long.class::isInstance).map(Long.class::cast)
                        .forEach(scopedOrgIds::add);
            }
        }
        assertTrue(scopedOrgIds.contains(3L));
        assertTrue(scopedOrgIds.contains(4L));
    }

    @Test
    void importCreatesCityCountyAndSchoolAdminsByOrgCode() {
        SysOrg province = organization(1L, null, "province", "贵州省");
        SysOrg city = organization(2L, 1L, "city", "贵阳市");
        SysOrg county = organization(3L, 2L, "county", "云岩区");
        SysOrg school = organization(4L, 3L, "school", "云岩区第一小学");
        when(orgCatalog.listAll()).thenReturn(java.util.List.of(province, city, county, school));
        stubImportRoles();
        when(sysUserMapper.selectList(any())).thenReturn(java.util.List.of());
        when(sysUserMapper.insert(any(SysUser.class))).thenReturn(1);

        SysUserImportResultVO result = service.importUsers(java.util.List.of(
                importRow(2, "市管理员", "city:2", "贵阳市", "city_admin", "市管理员A", "", "1"),
                importRow(3, "区县管理员", "county:3", "云岩区", "county_admin", "区县管理员A", "123456", "启用"),
                importRow(4, "学校管理员", "school:4", "云岩区第一小学", "school_admin", "学校管理员A", "", "0")
        ));

        assertEquals(3, result.getTotal());
        assertEquals(3, result.getImported());
        assertEquals(1, result.getCityImported());
        assertEquals(1, result.getCountyImported());
        assertEquals(1, result.getSchoolImported());
        assertEquals(0, result.getFailed());

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(sysUserMapper, times(3)).insert(captor.capture());
        var users = captor.getAllValues().stream()
                .collect(java.util.stream.Collectors.toMap(SysUser::getUsername, user -> user));
        assertEquals(2L, users.get("city_admin").getOrgId());
        assertEquals(3L, users.get("county_admin").getOrgId());
        assertEquals(4L, users.get("school_admin").getOrgId());
        assertEquals(10L, users.get("city_admin").getRoleId());
        assertEquals(11L, users.get("county_admin").getRoleId());
        assertEquals(12L, users.get("school_admin").getRoleId());
        assertEquals("Aa123456", users.get("school_admin").getPassword());
        assertEquals(0, users.get("school_admin").getStatus());
        verify(adminLoginSnapshotCache).writeBatch(any());
    }

    @Test
    void importReportsDuplicateAndTypeMismatchRowsWithoutStoppingOthers() {
        SysOrg province = organization(1L, null, "province", "贵州省");
        SysOrg city = organization(2L, 1L, "city", "贵阳市");
        SysOrg county = organization(3L, 2L, "county", "云岩区");
        SysOrg school = organization(4L, 3L, "school", "云岩区第一小学");
        when(orgCatalog.listAll()).thenReturn(java.util.List.of(province, city, county, school));
        stubImportRoles();
        when(sysUserMapper.selectList(any())).thenReturn(java.util.List.of());
        when(sysUserMapper.insert(any(SysUser.class))).thenReturn(1);

        SysUserImportResultVO result = service.importUsers(java.util.List.of(
                importRow(2, "学校管理员", "school:4", "云岩区第一小学", "school_admin", "张三", "", "1"),
                importRow(3, "学校管理员", "school:4", "云岩区第一小学", "school_admin", "李四", "", "1"),
                importRow(4, "学校管理员", "school:4", "云岩区第一小学", "school_admin_b", "王五", "", "1"),
                importRow(5, "区县管理员", "school:4", "云岩区第一小学", "county_bad", "赵六", "", "1")
        ));

        assertEquals(4, result.getTotal());
        assertEquals(1, result.getImported());
        assertEquals(3, result.getFailed());
        assertTrue(result.getErrors().stream().anyMatch(error ->
                error.getReason().contains("登录名已存在或在本文件中重复")));
        assertTrue(result.getErrors().stream().anyMatch(error ->
                error.getReason().contains("该机构已经存在同类型管理员账号")));
        assertTrue(result.getErrors().stream().anyMatch(error ->
                error.getReason().contains("与管理员类型不匹配")));
    }

    private void stubImportRoles() {
        SysRole cityRole = role(10L, 4);
        cityRole.setRoleKey("city_admin");
        SysRole countyRole = role(11L, 4);
        countyRole.setRoleKey("county_admin");
        SysRole schoolRole = role(12L, 3);
        schoolRole.setRoleKey("school_admin");
        when(rbacService.findEnabledRoleByKey("city_admin")).thenReturn(cityRole);
        when(rbacService.findEnabledRoleByKey("county_admin")).thenReturn(countyRole);
        when(rbacService.findEnabledRoleByKey("school_admin")).thenReturn(schoolRole);
    }

    private SysUserImportRowDTO importRow(Integer lineNo, String adminType, String orgCode,
                                          String orgName, String username, String realName,
                                          String password, String status) {
        SysUserImportRowDTO row = new SysUserImportRowDTO();
        row.setLineNo(lineNo);
        row.setAdminType(adminType);
        row.setOrgCode(orgCode);
        row.setOrgName(orgName);
        row.setUsername(username);
        row.setRealName(realName);
        row.setPassword(password);
        row.setStatus(status);
        return row;
    }

    private void stubViewer(Long orgId) {
        SysUser existing = new SysUser();
        existing.setId(2L);
        existing.setRole(Roles.ADMIN);
        existing.setRoleId(2L);
        existing.setOrgId(orgId);
        when(sysUserMapper.selectById(2L)).thenReturn(existing);
    }

    private SysUserUpdateRequestDTO viewerUpdate(Long orgId) {
        SysUserUpdateRequestDTO dto = new SysUserUpdateRequestDTO();
        dto.setRealName("只读账号");
        dto.setRoleId(2L);
        dto.setOrgId(orgId);
        return dto;
    }

    private SysRole role(Long id, int dataScope) {
        SysRole role = new SysRole();
        role.setId(id);
        role.setRoleKey("role_" + id);
        role.setRoleName("角色" + id);
        role.setDataScope(dataScope);
        role.setStatus(1);
        role.setSuperAdmin(0);
        return role;
    }

    private SysUser exportUser(Long id, Long orgId, Long roleId, String username, String realName) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setOrgId(orgId);
        user.setRoleId(roleId);
        user.setUsername(username);
        user.setRealName(realName);
        return user;
    }

    private SysOrg organization(Long id, Long parentId, String type, String name) {
        SysOrg org = new SysOrg();
        org.setId(id);
        org.setParentId(parentId);
        org.setType(type);
        org.setName(name);
        org.setCode(type + ":" + id);
        org.setStatus(1);
        org.setSortNo(0);
        return org;
    }
}
