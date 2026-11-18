package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.AccountAllocationRequestDTO;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.AccountAllocationMapper;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.service.AccountAllocationService;
import com.guizhou.survey.auth.service.OrgCatalogService;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.auth.support.AdminAccountCredentialService;
import com.guizhou.survey.auth.support.AdminLoginSnapshotCache;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.auth.support.AllocationCipher;
import com.guizhou.survey.auth.support.InitialPasswordPolicy;
import com.guizhou.survey.auth.support.PasswordVerifier;
import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccountAllocationServiceTest {
    private final SysUserMapper userMapper = mock(SysUserMapper.class);
    private final AccountAllocationMapper batchMapper = mock(AccountAllocationMapper.class);
    private final OrgScopeService scope = mock(OrgScopeService.class);
    private final OrgCatalogService orgCatalog = mock(OrgCatalogService.class);
    private final AllocationCipher cipher = mock(AllocationCipher.class);
    private final PasswordVerifier passwordVerifier = mock(PasswordVerifier.class);
    private final ObjectMapper json = new ObjectMapper();
    private final InitialPasswordPolicy initialPasswordPolicy = mock(InitialPasswordPolicy.class);
    private final RbacService rbacService = mock(RbacService.class);
    private final AdminAccountCredentialService credentialService = mock(AdminAccountCredentialService.class);
    private final AdminLoginSnapshotCache adminLoginSnapshotCache = mock(AdminLoginSnapshotCache.class);
    private final AfterCommitExecutor afterCommitExecutor = mock(AfterCommitExecutor.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final AccountAllocationService service = new AccountAllocationService(
            userMapper, batchMapper, scope, orgCatalog, cipher, passwordVerifier, json,
            initialPasswordPolicy, rbacService, credentialService, adminLoginSnapshotCache,
            afterCommitExecutor, redis);

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), SysUser.class);
    }

    @BeforeEach
    void setUp() {
        doAnswer(invocation -> {
            invocation.<Runnable>getArgument(0).run();
            return null;
        }).when(afterCommitExecutor).execute(any(Runnable.class));
        UserContext.set(LoginUser.builder()
                .userId(1L)
                .role(Roles.ADMIN)
                .permissions(List.of(AdminPermissions.USER_ALLOCATE))
                .build());
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    void previewExpandsProvinceSelectionToSchoolAccountsOnly() {
        SysRole role = role(10L, DataScope.ORG_ONLY.getCode());
        when(rbacService.requireEnabledRole(role.getId())).thenReturn(role);
        Map<Long, SysOrg> organizations = organizationTree();
        when(orgCatalog.listAll()).thenReturn(new ArrayList<>(organizations.values()));
        when(orgCatalog.requireActiveAll(any())).thenReturn(organizations);
        when(userMapper.selectList(any())).thenReturn(List.of());

        AccountAllocationRequestDTO request = request(List.of(1L), role.getId());
        var preview = service.preview(request);

        assertThat(preview).extracting(item -> item.getOrgId()).containsExactly(4L, 5L);
        assertThat(preview).allMatch(item -> item.getOrgName().startsWith("学校"));
    }

    @Test
    void previewCreatesCountyAccountAtSelectedCountyForCountyRole() {
        SysRole role = role(11L, DataScope.ORG_AND_DESCENDANTS.getCode());
        role.setRoleKey("county_admin");
        role.setRoleName("区县管理员");
        when(rbacService.requireEnabledRole(role.getId())).thenReturn(role);
        Map<Long, SysOrg> organizations = organizationTree();
        when(orgCatalog.listAll()).thenReturn(new ArrayList<>(organizations.values()));
        when(orgCatalog.requireActiveAll(any())).thenReturn(organizations);
        when(userMapper.selectList(any())).thenReturn(List.of());

        var preview = service.preview(request(List.of(3L), role.getId()));

        assertThat(preview).extracting(item -> item.getOrgId()).containsExactly(3L);
        assertThat(preview).extracting(item -> item.getOrgName()).containsExactly("云岩区");
    }

    @Test
    void previewCreatesCityAccountAtSelectedCityForCityRole() {
        SysRole role = role(12L, DataScope.ORG_AND_DESCENDANTS.getCode());
        role.setRoleKey("city_admin");
        role.setRoleName("市管理员");
        when(rbacService.requireEnabledRole(role.getId())).thenReturn(role);
        Map<Long, SysOrg> organizations = organizationTree();
        when(orgCatalog.listAll()).thenReturn(new ArrayList<>(organizations.values()));
        when(orgCatalog.requireActiveAll(any())).thenReturn(organizations);
        when(userMapper.selectList(any())).thenReturn(List.of());

        var preview = service.preview(request(List.of(2L), role.getId()));

        assertThat(preview).extracting(item -> item.getOrgId()).containsExactly(2L);
        assertThat(preview).extracting(item -> item.getOrgName()).containsExactly("贵阳市");
    }

    @Test
    void previewAllowsMoreThanFiveHundredSchools() {
        SysRole role = role(10L, DataScope.ORG_ONLY.getCode());
        when(rbacService.requireEnabledRole(role.getId())).thenReturn(role);
        List<SysOrg> organizations = new ArrayList<>();
        organizations.add(organization(1L, null, "province", "贵州省"));
        organizations.add(organization(2L, 1L, "county", "测试区县"));
        for (long id = 100L; id < 601L; id++) {
            organizations.add(organization(id, 2L, "school", "学校" + id));
        }
        when(orgCatalog.listAll()).thenReturn(organizations);
        Map<Long, SysOrg> schools = new LinkedHashMap<>();
        for (SysOrg organization : organizations) {
            if ("school".equals(organization.getType())) {
                schools.put(organization.getId(), organization);
            }
        }
        when(orgCatalog.requireActiveAll(any())).thenReturn(schools);
        when(userMapper.selectList(any())).thenReturn(List.of());

        assertThat(service.preview(request(List.of(2L), role.getId()))).hasSize(501);
    }

    private AccountAllocationRequestDTO request(List<Long> orgIds, Long roleId) {
        AccountAllocationRequestDTO request = new AccountAllocationRequestDTO();
        request.setOrgIds(orgIds);
        request.setRoleId(roleId);
        request.setRequestId("request-id-123456");
        return request;
    }

    private SysRole role(Long id, Integer dataScope) {
        SysRole role = new SysRole();
        role.setId(id);
        role.setRoleKey("school_admin");
        role.setRoleName("学校管理员");
        role.setStatus(1);
        role.setDataScope(dataScope);
        return role;
    }

    private Map<Long, SysOrg> organizationTree() {
        Map<Long, SysOrg> organizations = new LinkedHashMap<>();
        organizations.put(1L, organization(1L, null, "province", "贵州省"));
        organizations.put(2L, organization(2L, 1L, "city", "贵阳市"));
        organizations.put(3L, organization(3L, 2L, "county", "云岩区"));
        organizations.put(4L, organization(4L, 3L, "school", "学校A"));
        organizations.put(5L, organization(5L, 3L, "school", "学校B"));
        return organizations;
    }

    private SysOrg organization(Long id, Long parentId, String type, String name) {
        SysOrg organization = new SysOrg();
        organization.setId(id);
        organization.setParentId(parentId);
        organization.setType(type);
        organization.setCode(type + ":" + id);
        organization.setName(name);
        organization.setStatus(1);
        organization.setSortNo(0);
        return organization;
    }
}
