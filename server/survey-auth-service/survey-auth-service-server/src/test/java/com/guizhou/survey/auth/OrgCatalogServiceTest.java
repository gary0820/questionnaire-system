package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.ScopedUserMapper;
import com.guizhou.survey.auth.mapper.SysOrgMapper;
import com.guizhou.survey.auth.mapper.SysRoleOrgMapper;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.mapper.model.ExamineeOrgRow;
import com.guizhou.survey.auth.service.OrgCatalogService;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.common.api.BizException;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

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
    @BeforeAll
    static void initTableMetadata() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "org-catalog-test");
        TableInfoHelper.initTableInfo(assistant, SysOrg.class);
        TableInfoHelper.initTableInfo(assistant, SysUser.class);
    }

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
        OrgCatalogService service = service(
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
                row("S-A", "贵阳市", "云岩区", "学校A"),
                row("S-B", "贵阳市", "南明区", "学校B")));
        when(adminMapper.selectList(any())).thenReturn(List.of());
        when(roleOrgMapper.selectList(null)).thenReturn(List.of());
        OrgCatalogService service = service(
                orgMapper, adminMapper, roleOrgMapper, userMapper);

        var result = service.syncFromExaminees();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SysOrg>> captor = ArgumentCaptor.forClass(List.class);
        verify(orgMapper).delete(any());
        verify(orgMapper, times(1)).insertBatch(captor.capture());
        assertThat(captor.getValue()).extracting(SysOrg::getType)
                .containsExactlyInAnyOrder("province", "city", "county", "county", "school", "school");
        assertThat(result.getCityCount()).isEqualTo(1);
        assertThat(result.getCountyCount()).isEqualTo(2);
        assertThat(result.getSchoolCount()).isEqualTo(2);
        assertThat(captor.getValue().stream()
                .filter(org -> "school".equals(org.getType()))
                .map(SysOrg::getCode))
                .containsExactlyInAnyOrder("S-A", "S-B");
        assertThat(result.getTotalCount()).isEqualTo(6);
    }

    @Test
    void syncRejectsLegacyWhitespaceDifferencesForSameSchoolId() {
        SysOrgMapper orgMapper = mock(SysOrgMapper.class);
        ScopedUserMapper userMapper = mock(ScopedUserMapper.class);
        SysUserMapper adminMapper = mock(SysUserMapper.class);
        SysRoleOrgMapper roleOrgMapper = mock(SysRoleOrgMapper.class);
        when(userMapper.listOrganizationRows()).thenReturn(List.of(
                row("S-A", "贵阳市", "云岩区", "测试小学"),
                row("S-A", "贵阳市", "云岩区", "测试\n小学")));
        when(adminMapper.selectList(any())).thenReturn(List.of());
        when(roleOrgMapper.selectList(null)).thenReturn(List.of());
        OrgCatalogService service = service(
                orgMapper, adminMapper, roleOrgMapper, userMapper);

        assertThatThrownBy(service::syncFromExaminees)
                .isInstanceOf(BizException.class)
                .hasMessageContaining("S-A");
    }

    @Test
    void syncRejectsSameSchoolIdWithDifferentSchoolNames() {
        SysOrgMapper orgMapper = mock(SysOrgMapper.class);
        ScopedUserMapper userMapper = mock(ScopedUserMapper.class);
        SysUserMapper adminMapper = mock(SysUserMapper.class);
        SysRoleOrgMapper roleOrgMapper = mock(SysRoleOrgMapper.class);
        when(userMapper.listOrganizationRows()).thenReturn(List.of(
                row("S-A", "贵阳市", "云岩区", "学校A"),
                row("S-A", "贵阳市", "南明区", "学校A")));
        OrgCatalogService service = service(
                orgMapper, adminMapper, roleOrgMapper, userMapper);

        assertThatThrownBy(service::syncFromExaminees)
                .isInstanceOf(BizException.class)
                .hasMessageContaining("S-A");
    }

    @Test
    void syncRefusesToOrphanExistingAdminAccount() {
        SysOrgMapper orgMapper = mock(SysOrgMapper.class);
        ScopedUserMapper userMapper = mock(ScopedUserMapper.class);
        SysUserMapper adminMapper = mock(SysUserMapper.class);
        SysRoleOrgMapper roleOrgMapper = mock(SysRoleOrgMapper.class);
        when(userMapper.listOrganizationRows())
                .thenReturn(List.of(row("S-A", "贵阳市", "云岩区", "学校A")));
        SysUser account = new SysUser();
        account.setId(10L);
        account.setOrgId(999L);
        when(adminMapper.selectList(any())).thenReturn(List.of(account));
        OrgCatalogService service = service(
                orgMapper, adminMapper, roleOrgMapper, userMapper);

        assertThatThrownBy(service::syncFromExaminees)
                .isInstanceOf(BizException.class)
                .hasMessageContaining("后台账号");
        verify(orgMapper, never()).delete(any());
    }

    @SuppressWarnings("unchecked")
    private OrgCatalogService service(SysOrgMapper orgMapper, SysUserMapper adminMapper,
                                      SysRoleOrgMapper roleOrgMapper, ScopedUserMapper userMapper) {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(any())).thenReturn("0");
        return new OrgCatalogService(orgMapper, adminMapper, roleOrgMapper, userMapper,
                redis, new AfterCommitExecutor());
    }

    private ExamineeOrgRow row(String schoolId, String city, String county, String school) {
        ExamineeOrgRow row = new ExamineeOrgRow();
        row.setSchoolId(schoolId);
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
