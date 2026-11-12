package com.guizhou.survey.auth;

import com.guizhou.survey.auth.entity.*;
import com.guizhou.survey.auth.mapper.*;
import com.guizhou.survey.auth.service.OrgCatalogService;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.*;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 机构归属、同名歧义和默认拒绝。@author survey @since 2026-11-10 */
class OrgScopeServiceTest {
    private SysUserMapper users;
    private SysRoleMapper roles;
    private SysRoleOrgMapper roleOrgs;
    private OrgCatalogService orgCatalog;
    private OrgScopeService service;
    private List<SysOrg> rows;

    @BeforeEach void setup() {
        users = mock(SysUserMapper.class);
        roles = mock(SysRoleMapper.class);
        roleOrgs = mock(SysRoleOrgMapper.class);
        orgCatalog = mock(OrgCatalogService.class);
        service = new OrgScopeService(users, roles, roleOrgs, orgCatalog);
        rows = new ArrayList<>(List.of(org(1L, null, "province", "演示省"), org(2L, 1L, "city", "甲市"),
                org(3L, 2L, "county", "甲县"), org(4L, 3L, "school", "学校A"),
                org(5L, 1L, "city", "乙市"), org(6L, 5L, "county", "乙县"), org(7L, 6L, "school", "学校B")));
        when(orgCatalog.listAll()).thenAnswer(call -> rows);
        when(orgCatalog.requireActive(anyLong())).thenAnswer(call -> requireActive((Long) call.getArgument(0)));
        SysUser viewer = new SysUser();
        viewer.setId(10L); viewer.setRole("admin"); viewer.setRoleId(1L); viewer.setStatus(1); viewer.setOrgId(4L);
        when(users.selectById(10L)).thenReturn(viewer);
        SysRole role = new SysRole();
        role.setId(1L); role.setRoleKey("school_viewer"); role.setStatus(1); role.setDataScope(4); role.setSuperAdmin(0);
        when(roles.selectById(1L)).thenReturn(role);
        when(roleOrgs.selectList(any())).thenReturn(List.of());
        UserContext.set(LoginUser.builder().userId(10L).role(Roles.ADMIN).roleId(1L)
                .dataScope(4).superAdmin(false).orgId(4L)
                .permissions(List.of(PermissionCodes.REPORT_VIEW)).build());
    }
    @AfterEach void clear() { UserContext.clear(); }

    @Test void schoolCannotSeeOtherCity() {
        var result = service.schools();
        assertEquals(1, result.size());
        assertEquals("学校A", result.get(0).getSchool());
        assertEquals("甲市", result.get(0).getCity());
    }

    @Test void rosterScopeDoesNotRequireReportPermission() {
        UserContext.get().setPermissions(List.of());
        var result = service.schoolsForScope();
        assertEquals(1, result.size());
        assertEquals("学校A", result.get(0).getSchool());
    }

    @Test void sameNameWithinSameCountyIsAmbiguousEvenIfOtherAccount() {
        rows.add(org(8L, 3L, "school", "学校A"));
        assertThrows(BizException.class, () -> service.schools());
    }

    @Test void sameNameInAnotherCityDoesNotMerge() {
        rows.get(6).setName("学校A");
        assertEquals(1, service.schools().size());
    }

    @Test void disabledAncestorDeniesAccess() {
        rows.get(2).setStatus(0);
        assertThrows(BizException.class, () -> service.schools());
        assertThrows(BizException.class, () -> service.requireActive(4L));
    }

    @Test void missingOrgAndCyclesAreRejected() {
        assertThrows(BizException.class, () -> service.requireActive(null));
        rows.get(2).setParentId(4L);
        assertThrows(BizException.class, () -> service.requireActive(4L));
    }

    @Test void changedAccountCannotKeepOldScope() {
        UserContext.get().setOrgId(7L);
        assertThrows(BizException.class, () -> service.schools());
    }

    private SysOrg org(Long id, Long parentId, String type, String name) {
        SysOrg org = new SysOrg();
        org.setId(id); org.setParentId(parentId); org.setType(type); org.setName(name);
        org.setCode("test-" + id); org.setStatus(1); org.setSortNo(0);
        return org;
    }

    private SysOrg requireActive(Long id) {
        SysOrg first = rows.stream().filter(item -> item.getId().equals(id)).findFirst().orElse(null);
        if (first == null) {
            throw new BizException(com.guizhou.survey.common.api.ResultCode.FORBIDDEN, "所属机构不存在");
        }
        SysOrg node = first;
        Set<Long> visited = new HashSet<>();
        while (node != null) {
            if (!visited.add(node.getId()) || !Integer.valueOf(1).equals(node.getStatus())) {
                throw new BizException(com.guizhou.survey.common.api.ResultCode.FORBIDDEN, "机构不可用");
            }
            if (node.getParentId() == null) {
                return first;
            }
            Long parentId = node.getParentId();
            node = rows.stream().filter(item -> item.getId().equals(parentId)).findFirst().orElse(null);
        }
        throw new BizException(com.guizhou.survey.common.api.ResultCode.FORBIDDEN, "机构归属不完整");
    }
}
