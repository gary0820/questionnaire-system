package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.guizhou.survey.auth.entity.SysMenu;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.entity.SysRoleMenu;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysMenuMapper;
import com.guizhou.survey.auth.mapper.SysRoleMapper;
import com.guizhou.survey.auth.mapper.SysRoleMenuMapper;
import com.guizhou.survey.auth.mapper.SysRoleOrgMapper;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.service.OrgCatalogService;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionCodes;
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
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Spy;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RbacServiceTest {
    @Mock private SysRoleMapper roleMapper;
    @Mock private SysMenuMapper menuMapper;
    @Mock private SysRoleMenuMapper roleMenuMapper;
    @Mock private SysRoleOrgMapper roleOrgMapper;
    @Mock private SysUserMapper userMapper;
    @Mock private OrgCatalogService orgCatalog;
    @Mock private SessionRevoker sessionRevoker;
    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> values;
    @Spy private com.fasterxml.jackson.databind.ObjectMapper objectMapper =
            new com.fasterxml.jackson.databind.ObjectMapper();
    @Spy private AfterCommitExecutor afterCommitExecutor = new AfterCommitExecutor();
    @InjectMocks private RbacService service;

    @BeforeAll
    static void initTableMetadata() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "rbac-test");
        TableInfoHelper.initTableInfo(assistant, SysUser.class);
        TableInfoHelper.initTableInfo(assistant, SysMenu.class);
    }

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(redis.opsForValue()).thenReturn(values);
        UserContext.set(LoginUser.builder()
                .role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.ALL))
                .build());
        SysUser user = new SysUser();
        user.setId(10L);
        when(userMapper.selectList(any())).thenReturn(List.of(user));
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    void selectingDirectoryOnlyStoresDirectoryAndKeepsExplicitChildren() {
        List<SysMenu> menus = menus();
        when(roleMapper.selectById(3L)).thenReturn(role());
        when(menuMapper.selectList(any())).thenReturn(List.of(menus.getFirst()), menus);

        service.saveMenus(3L, List.of(30_000L));

        ArgumentCaptor<SysRoleMenu> captor = ArgumentCaptor.forClass(SysRoleMenu.class);
        verify(roleMenuMapper).insert(captor.capture());
        assertThat(captor.getAllValues()).extracting(SysRoleMenu::getMenuId)
                .containsExactly(30_000L);
        assertThat(captor.getAllValues()).extracting(SysRoleMenu::getRoleId).containsOnly(3L);
        verify(sessionRevoker).invalidateAdminSessions(List.of(10L));
    }

    @Test
    void selectingRouteDoesNotGrantItsButtonSiblings() {
        List<SysMenu> menus = menus();
        when(roleMapper.selectById(3L)).thenReturn(role());
        when(menuMapper.selectList(any())).thenReturn(List.of(menus.get(1)), menus);

        service.saveMenus(3L, List.of(7L));

        ArgumentCaptor<SysRoleMenu> captor = ArgumentCaptor.forClass(SysRoleMenu.class);
        verify(roleMenuMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        assertThat(captor.getAllValues()).extracting(SysRoleMenu::getMenuId)
                .containsExactlyInAnyOrder(30_000L, 7L);
    }

    @Test
    void partialSelectionKeepsOnlyRequestedButtons() {
        List<SysMenu> menus = menus();
        when(roleMapper.selectById(3L)).thenReturn(role());
        when(menuMapper.selectList(any())).thenReturn(
                List.of(menus.getFirst(), menus.get(1), menus.get(2)), menus);

        service.saveMenus(3L, List.of(30_000L, 7L, 701L));

        ArgumentCaptor<SysRoleMenu> captor = ArgumentCaptor.forClass(SysRoleMenu.class);
        verify(roleMenuMapper, org.mockito.Mockito.times(3)).insert(captor.capture());
        assertThat(captor.getAllValues()).extracting(SysRoleMenu::getMenuId)
                .containsExactlyInAnyOrder(30_000L, 7L, 701L);
    }

    private SysRole role() {
        SysRole role = new SysRole();
        role.setId(3L);
        role.setRoleKey("school_admin");
        role.setStatus(1);
        role.setSuperAdmin(0);
        role.setDataScope(3);
        return role;
    }

    private List<SysMenu> menus() {
        return List.of(
                menu(30_000L, null, "M", "监测业务"),
                menu(7L, 30_000L, "C", "答卷管理"),
                menu(701L, 7L, "F", "导出答卷"),
                menu(702L, 7L, "F", "查看答卷详情"));
    }

    private SysMenu menu(Long id, Long parentId, String type, String name) {
        SysMenu menu = new SysMenu();
        menu.setId(id);
        menu.setParentId(parentId);
        menu.setMenuType(type);
        menu.setMenuName(name);
        menu.setStatus(1);
        menu.setSortNo(10);
        menu.setVisible(1);
        return menu;
    }
}
