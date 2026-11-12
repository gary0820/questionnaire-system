package com.guizhou.survey.auth;

import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.ScopedUserMapper;
import com.guizhou.survey.auth.mapper.SysOrgMapper;
import com.guizhou.survey.auth.mapper.SysRoleOrgMapper;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.mapper.model.ExamineeOrgRow;
import com.guizhou.survey.auth.service.OrgCatalogService;
import com.guizhou.survey.common.api.BizException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrgCatalogServiceTest {
    @Test
    void readsPersistedOrganizationsWithoutScanningExaminees() {
        SysOrgMapper orgMapper = mock(SysOrgMapper.class);
        ScopedUserMapper userMapper = mock(ScopedUserMapper.class);
        SysUserMapper adminMapper = mock(SysUserMapper.class);
        SysRoleOrgMapper roleOrgMapper = mock(SysRoleOrgMapper.class);
        List<SysOrg> persisted = List.of(
                organization(1L, null, "province", "贵州省"),
                organization(2L, 1L, "city", "贵阳市"));
        when(orgMapper.selectList(any())).thenReturn(persisted);
        OrgCatalogService service = new OrgCatalogService(
                orgMapper, adminMapper, roleOrgMapper, userMapper);

        assertThat(service.listAll()).containsExactlyElementsOf(persisted);

        verify(userMapper, never()).listOrganizationRows();
    }

    @Test
    void syncReplacesSysOrgWithRowsAggregatedFromExaminees() {
        SysOrgMapper orgMapper = mock(SysOrgMapper.class);
        ScopedUserMapper userMapper = mock(ScopedUserMapper.class);
        SysUserMapper adminMapper = mock(SysUserMapper.class);
        SysRoleOrgMapper roleOrgMapper = mock(SysRoleOrgMapper.class);
        when(userMapper.listOrganizationRows()).thenReturn(List.of(
                row("贵阳市", "云岩区", "学校A"),
                row("贵阳市", "南明区", "学校B")));
        when(adminMapper.selectList(any())).thenReturn(List.of());
        when(roleOrgMapper.selectList(null)).thenReturn(List.of());
        OrgCatalogService service = new OrgCatalogService(
                orgMapper, adminMapper, roleOrgMapper, userMapper);

        var result = service.syncFromExaminees();

        ArgumentCaptor<SysOrg> captor = ArgumentCaptor.forClass(SysOrg.class);
        verify(orgMapper).delete(any());
        verify(orgMapper, times(6)).insert(captor.capture());
        assertThat(captor.getAllValues()).extracting(SysOrg::getType)
                .containsExactlyInAnyOrder("province", "city", "county", "county", "school", "school");
        assertThat(result.getCityCount()).isEqualTo(1);
        assertThat(result.getCountyCount()).isEqualTo(2);
        assertThat(result.getSchoolCount()).isEqualTo(2);
        assertThat(result.getTotalCount()).isEqualTo(6);
    }

    @Test
    void syncRefusesToOrphanExistingAdminAccount() {
        SysOrgMapper orgMapper = mock(SysOrgMapper.class);
        ScopedUserMapper userMapper = mock(ScopedUserMapper.class);
        SysUserMapper adminMapper = mock(SysUserMapper.class);
        SysRoleOrgMapper roleOrgMapper = mock(SysRoleOrgMapper.class);
        when(userMapper.listOrganizationRows())
                .thenReturn(List.of(row("贵阳市", "云岩区", "学校A")));
        SysUser account = new SysUser();
        account.setId(10L);
        account.setOrgId(999L);
        when(adminMapper.selectList(any())).thenReturn(List.of(account));
        OrgCatalogService service = new OrgCatalogService(
                orgMapper, adminMapper, roleOrgMapper, userMapper);

        assertThatThrownBy(service::syncFromExaminees)
                .isInstanceOf(BizException.class)
                .hasMessageContaining("后台账号");
        verify(orgMapper, never()).delete(any());
    }

    private ExamineeOrgRow row(String city, String county, String school) {
        ExamineeOrgRow row = new ExamineeOrgRow();
        row.setCity(city);
        row.setCounty(county);
        row.setSchoolName(school);
        return row;
    }

    private SysOrg organization(Long id, Long parentId, String type, String name) {
        SysOrg org = new SysOrg();
        org.setId(id);
        org.setParentId(parentId);
        org.setType(type);
        org.setCode(type + ":" + id);
        org.setName(name);
        org.setStatus(1);
        org.setSortNo(0);
        return org;
    }
}
