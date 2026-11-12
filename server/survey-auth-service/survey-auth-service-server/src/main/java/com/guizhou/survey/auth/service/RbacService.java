package com.guizhou.survey.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guizhou.survey.auth.api.dto.SysMenuSaveRequestDTO;
import com.guizhou.survey.auth.api.dto.SysRoleSaveRequestDTO;
import com.guizhou.survey.auth.api.vo.AdminMenuVO;
import com.guizhou.survey.auth.api.vo.SysRoleVO;
import com.guizhou.survey.auth.entity.SysMenu;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.entity.SysRoleMenu;
import com.guizhou.survey.auth.entity.SysRoleOrg;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysMenuMapper;
import com.guizhou.survey.auth.mapper.SysRoleMapper;
import com.guizhou.survey.auth.mapper.SysRoleMenuMapper;
import com.guizhou.survey.auth.mapper.SysRoleOrgMapper;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.util.UuidUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 后台角色、菜单、按钮和数据范围授权。 */
@Service
@RequiredArgsConstructor
public class RbacService {
    private static final int ENABLED = 1;
    private static final Set<String> COMPONENTS = Set.of(
            "Home", "QuestionnaireManage", "QuestionManage", "RuleManage", "RoleManage",
            "RosterManage", "AnswerManage", "AnswerSpool", "SysUserManage",
            "SysRoleManage", "SysMenuManage");

    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysRoleOrgMapper roleOrgMapper;
    private final SysUserMapper userMapper;
    private final OrgCatalogService orgCatalog;
    private final SessionRevoker sessionRevoker;

    public SysRole requireEnabledRole(Long roleId) {
        SysRole role = roleId == null ? null : roleMapper.selectById(roleId);
        if (role == null || !Integer.valueOf(ENABLED).equals(role.getStatus())) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号的角色不存在或已停用");
        }
        if (DataScope.fromCode(role.getDataScope()) == null) {
            throw new BizException(ResultCode.FORBIDDEN, "角色数据范围配置无效");
        }
        return role;
    }

    public SysRole findRole(Long roleId) {
        return roleId == null ? null : roleMapper.selectById(roleId);
    }

    public List<SysRoleVO> listRoles() {
        PermissionChecker.require(PermissionCodes.ROLE_VIEW);
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .orderByAsc(SysRole::getSortNo).orderByAsc(SysRole::getId))
                .stream().map(this::toRoleVO).toList();
    }

    public List<SysRoleVO> listEnabledRoles() {
        PermissionChecker.require(PermissionCodes.USER_VIEW);
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getStatus, ENABLED)
                        .orderByAsc(SysRole::getSortNo).orderByAsc(SysRole::getId))
                .stream().map(this::toRoleVO).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createRole(SysRoleSaveRequestDTO dto) {
        PermissionChecker.require(PermissionCodes.ROLE_ADD);
        SysRole role = new SysRole();
        role.setId(UuidUtils.nextId());
        role.setRoleKey(dto.getRoleKey().trim());
        role.setRoleName(dto.getRoleName().trim());
        role.setSortNo(dto.getSortNo() == null ? 0 : dto.getSortNo());
        role.setDataScope(dto.getDataScope());
        role.setSuperAdmin(0);
        role.setStatus(dto.getStatus());
        try {
            roleMapper.insert(role);
        } catch (DuplicateKeyException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色编码已存在");
        }
        return role.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRole(Long id, SysRoleSaveRequestDTO dto) {
        PermissionChecker.require(PermissionCodes.ROLE_EDIT);
        SysRole role = requireRole(id);
        if (Integer.valueOf(1).equals(role.getSuperAdmin())) {
            if (!role.getRoleKey().equals(dto.getRoleKey())
                    || !Integer.valueOf(1).equals(dto.getStatus())
                    || !Integer.valueOf(DataScope.ALL.getCode()).equals(dto.getDataScope())) {
                throw new BizException(ResultCode.BIZ_ERROR, "内置超级管理员角色不可修改编码、状态或数据范围");
            }
        }
        try {
            roleMapper.update(null, new LambdaUpdateWrapper<SysRole>()
                    .eq(SysRole::getId, id)
                    .set(SysRole::getRoleKey, dto.getRoleKey().trim())
                    .set(SysRole::getRoleName, dto.getRoleName().trim())
                    .set(SysRole::getSortNo, dto.getSortNo() == null ? 0 : dto.getSortNo())
                    .set(SysRole::getDataScope, dto.getDataScope())
                    .set(SysRole::getStatus, dto.getStatus()));
        } catch (DuplicateKeyException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色编码已存在");
        }
        revokeRoleUsers(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(Long id) {
        PermissionChecker.require(PermissionCodes.ROLE_REMOVE);
        SysRole role = requireRole(id);
        if (Integer.valueOf(1).equals(role.getSuperAdmin())) {
            throw new BizException(ResultCode.BIZ_ERROR, "内置超级管理员角色不可删除");
        }
        Long users = userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getRoleId, id));
        if (users != null && users > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "该角色仍有账号，不能删除");
        }
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, id));
        roleOrgMapper.delete(new LambdaQueryWrapper<SysRoleOrg>().eq(SysRoleOrg::getRoleId, id));
        roleMapper.deleteById(id);
    }

    public List<Long> menuIds(Long roleId) {
        requireRole(roleId);
        return roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                        .eq(SysRoleMenu::getRoleId, roleId).orderByAsc(SysRoleMenu::getMenuId))
                .stream().map(SysRoleMenu::getMenuId).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveMenus(Long roleId, List<Long> menuIds) {
        PermissionChecker.require(PermissionCodes.ROLE_ASSIGN);
        SysRole role = requireRole(roleId);
        if (Integer.valueOf(1).equals(role.getSuperAdmin())) {
            throw new BizException(ResultCode.BIZ_ERROR, "超级管理员自动拥有全部权限，无需分配");
        }
        Set<Long> requested = menuIds == null ? Set.of() : menuIds.stream()
                .filter(Objects::nonNull).collect(Collectors.toCollection(HashSet::new));
        if (!requested.isEmpty()) {
            List<SysMenu> selectedMenus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                    .in(SysMenu::getId, requested).eq(SysMenu::getStatus, ENABLED));
            if (selectedMenus.size() != requested.size()) {
                throw new BizException(ResultCode.BIZ_ERROR, "包含不存在或已停用的菜单");
            }
            List<SysMenu> allMenus = menuMapper.selectList(null);
            Map<Long, SysMenu> byId = allMenus.stream()
                    .collect(Collectors.toMap(SysMenu::getId, value -> value));
            Map<Long, List<SysMenu>> childrenByParent = allMenus.stream()
                    .filter(menu -> menu.getParentId() != null)
                    .collect(Collectors.groupingBy(SysMenu::getParentId));
            Set<Long> normalized = new HashSet<>(requested);
            for (Long menuId : requested) {
                SysMenu current = byId.get(menuId);
                Set<Long> seen = new HashSet<>();
                while (current != null && current.getParentId() != null && seen.add(current.getId())) {
                    normalized.add(current.getParentId());
                    current = byId.get(current.getParentId());
                }
                SysMenu selected = byId.get(menuId);
                if (selected != null && "M".equals(selected.getMenuType())) {
                    addEnabledDescendants(menuId, childrenByParent, normalized, new HashSet<>());
                }
            }
            requested = normalized;
        }
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, roleId));
        for (Long menuId : requested.stream().sorted().toList()) {
            SysRoleMenu relation = new SysRoleMenu();
            relation.setId(UuidUtils.nextId());
            relation.setRoleId(roleId);
            relation.setMenuId(menuId);
            roleMenuMapper.insert(relation);
        }
        revokeRoleUsers(roleId);
    }

    public List<Long> orgIds(Long roleId) {
        requireRole(roleId);
        return roleOrgMapper.selectList(new LambdaQueryWrapper<SysRoleOrg>()
                        .eq(SysRoleOrg::getRoleId, roleId).orderByAsc(SysRoleOrg::getOrgId))
                .stream().map(SysRoleOrg::getOrgId).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveOrgs(Long roleId, List<Long> orgIds) {
        PermissionChecker.require(PermissionCodes.ROLE_ASSIGN);
        SysRole role = requireRole(roleId);
        if (DataScope.fromCode(role.getDataScope()) != DataScope.CUSTOM_ORG_SUBTREE) {
            throw new BizException(ResultCode.BIZ_ERROR, "只有“指定机构子树”角色需要配置机构");
        }
        List<Long> requested = normalizeOrgIds(orgIds == null ? List.of() : orgIds);
        if (requested.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "请至少选择一个授权机构");
        }
        roleOrgMapper.delete(new LambdaQueryWrapper<SysRoleOrg>().eq(SysRoleOrg::getRoleId, roleId));
        for (Long orgId : requested) {
            SysRoleOrg relation = new SysRoleOrg();
            relation.setId(UuidUtils.nextId());
            relation.setRoleId(roleId);
            relation.setOrgId(orgId);
            roleOrgMapper.insert(relation);
        }
        revokeRoleUsers(roleId);
    }

    private List<Long> normalizeOrgIds(List<Long> ids) {
        Set<Long> selected = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (selected.isEmpty()) {
            return List.of();
        }
        Map<Long, SysOrg> byId = orgCatalog.listAll().stream()
                .collect(Collectors.toMap(SysOrg::getId, value -> value));
        for (Long id : selected) {
            SysOrg org = byId.get(id);
            if (org == null || !Integer.valueOf(ENABLED).equals(org.getStatus())) {
                throw new BizException(ResultCode.BIZ_ERROR, "包含不存在或已停用的机构");
            }
        }
        return selected.stream().filter(id -> {
            SysOrg current = byId.get(id);
            Set<Long> seen = new HashSet<>();
            while (current != null && current.getParentId() != null && seen.add(current.getId())) {
                if (selected.contains(current.getParentId())) {
                    return false;
                }
                current = byId.get(current.getParentId());
            }
            return true;
        }).sorted().toList();
    }

    public List<AdminMenuVO> menuTreeForRole(SysRole role) {
        List<SysMenu> menus;
        if (Integer.valueOf(1).equals(role.getSuperAdmin())) {
            menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                    .eq(SysMenu::getStatus, ENABLED)
                    .orderByAsc(SysMenu::getSortNo).orderByAsc(SysMenu::getId));
        } else {
            List<Long> ids = menuIds(role.getId());
            if (ids.isEmpty()) {
                return List.of();
            }
            menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                    .in(SysMenu::getId, ids).eq(SysMenu::getStatus, ENABLED)
                    .orderByAsc(SysMenu::getSortNo).orderByAsc(SysMenu::getId));
        }
        return buildTree(menus);
    }

    public List<String> permissions(SysRole role) {
        if (Integer.valueOf(1).equals(role.getSuperAdmin())) {
            return List.of(PermissionCodes.ALL);
        }
        List<Long> ids = menuIds(role.getId());
        if (ids.isEmpty()) {
            return List.of();
        }
        return menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                        .in(SysMenu::getId, ids).eq(SysMenu::getStatus, ENABLED)
                        .isNotNull(SysMenu::getPermission))
                .stream().map(SysMenu::getPermission).filter(StringUtils::hasText)
                .distinct().sorted().toList();
    }

    public List<AdminMenuVO> allMenuTree() {
        PermissionChecker.requireAny(PermissionCodes.MENU_VIEW, PermissionCodes.ROLE_VIEW,
                PermissionCodes.ROLE_ASSIGN);
        List<SysMenu> menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getSortNo).orderByAsc(SysMenu::getId));
        return buildTree(menus);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createMenu(SysMenuSaveRequestDTO dto) {
        PermissionChecker.require(PermissionCodes.MENU_ADD);
        SysMenu menu = new SysMenu();
        menu.setId(UuidUtils.nextId());
        applyMenu(menu, dto, null);
        try {
            menuMapper.insert(menu);
        } catch (DuplicateKeyException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "菜单标识冲突");
        }
        revokeSuperAdmins();
        return menu.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateMenu(Long id, SysMenuSaveRequestDTO dto) {
        PermissionChecker.require(PermissionCodes.MENU_EDIT);
        SysMenu menu = requireMenu(id);
        applyMenu(menu, dto, id);
        menuMapper.updateById(menu);
        revokeMenuRoleUsers(id);
        revokeSuperAdmins();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteMenu(Long id) {
        PermissionChecker.require(PermissionCodes.MENU_REMOVE);
        SysMenu menu = requireMenu(id);
        if (menuMapper.selectCount(new LambdaQueryWrapper<SysMenu>().eq(SysMenu::getParentId, id)) > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "请先删除下级菜单");
        }
        List<Long> roleIds = roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                        .eq(SysRoleMenu::getMenuId, id))
                .stream().map(SysRoleMenu::getRoleId).distinct().toList();
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getMenuId, id));
        menuMapper.deleteById(id);
        roleIds.forEach(this::revokeRoleUsers);
        revokeSuperAdmins();
    }

    private void applyMenu(SysMenu menu, SysMenuSaveRequestDTO dto, Long currentId) {
        String type = dto.getMenuType();
        if ("F".equals(type)) {
            if (!StringUtils.hasText(dto.getPermission())) {
                throw new BizException(ResultCode.BIZ_ERROR, "按钮必须配置权限标识");
            }
            dto.setPath(null);
            dto.setComponent(null);
        } else if ("C".equals(type)) {
            if (dto.getPath() == null || !dto.getPath().matches("^[a-zA-Z0-9_/-]*$")
                    || !COMPONENTS.contains(dto.getComponent())) {
                throw new BizException(ResultCode.BIZ_ERROR, "路由必须使用允许的组件键并配置路径");
            }
        }
        if (currentId != null && Objects.equals(currentId, dto.getParentId())) {
            throw new BizException(ResultCode.BIZ_ERROR, "上级菜单不能是自身");
        }
        if (dto.getParentId() != null && menuMapper.selectById(dto.getParentId()) == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "上级菜单不存在");
        }
        menu.setParentId(dto.getParentId());
        menu.setMenuName(dto.getMenuName().trim());
        menu.setMenuType(type);
        menu.setPath(StringUtils.hasText(dto.getPath()) ? dto.getPath().trim() : null);
        menu.setComponent(StringUtils.hasText(dto.getComponent()) ? dto.getComponent().trim() : null);
        menu.setPermission(StringUtils.hasText(dto.getPermission()) ? dto.getPermission().trim() : null);
        menu.setIcon(StringUtils.hasText(dto.getIcon()) ? dto.getIcon().trim() : null);
        menu.setSortNo(dto.getSortNo());
        menu.setVisible(dto.getVisible());
        menu.setStatus(dto.getStatus());
    }

    private List<AdminMenuVO> buildTree(List<SysMenu> menus) {
        Map<Long, AdminMenuVO> nodes = new LinkedHashMap<>();
        menus.stream().sorted(Comparator.comparing(SysMenu::getSortNo).thenComparing(SysMenu::getId))
                .forEach(menu -> nodes.put(menu.getId(), toMenuVO(menu)));
        List<AdminMenuVO> roots = new ArrayList<>();
        for (AdminMenuVO node : nodes.values()) {
            AdminMenuVO parent = nodes.get(node.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    private AdminMenuVO toMenuVO(SysMenu menu) {
        AdminMenuVO vo = new AdminMenuVO();
        vo.setId(menu.getId());
        vo.setParentId(menu.getParentId());
        vo.setName(menu.getMenuName());
        vo.setType(menu.getMenuType());
        vo.setPath(menu.getPath());
        vo.setComponent(menu.getComponent());
        vo.setPermission(menu.getPermission());
        vo.setIcon(menu.getIcon());
        vo.setSortNo(menu.getSortNo());
        vo.setVisible(menu.getVisible());
        return vo;
    }

    private SysRoleVO toRoleVO(SysRole role) {
        SysRoleVO vo = new SysRoleVO(role.getId(), role.getRoleKey(), role.getRoleName(),
                role.getSortNo(), role.getDataScope(), Integer.valueOf(1).equals(role.getSuperAdmin()),
                role.getStatus(), role.getCreateTime(), null, null);
        vo.setMenuIds(menuIdsForRole(role.getId()));
        vo.setOrgIds(orgIdsForRole(role.getId()));
        return vo;
    }

    private List<Long> menuIdsForRole(Long roleId) {
        return roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                        .eq(SysRoleMenu::getRoleId, roleId).orderByAsc(SysRoleMenu::getMenuId))
                .stream().map(SysRoleMenu::getMenuId).toList();
    }

    private List<Long> orgIdsForRole(Long roleId) {
        return roleOrgMapper.selectList(new LambdaQueryWrapper<SysRoleOrg>()
                        .eq(SysRoleOrg::getRoleId, roleId).orderByAsc(SysRoleOrg::getOrgId))
                .stream().map(SysRoleOrg::getOrgId).toList();
    }

    private SysRole requireRole(Long id) {
        SysRole role = id == null ? null : roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色不存在");
        }
        return role;
    }

    private SysMenu requireMenu(Long id) {
        SysMenu menu = id == null ? null : menuMapper.selectById(id);
        if (menu == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "菜单不存在");
        }
        return menu;
    }

    private void revokeMenuRoleUsers(Long menuId) {
        roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getMenuId, menuId))
                .stream().map(SysRoleMenu::getRoleId).distinct().forEach(this::revokeRoleUsers);
    }

    private void addEnabledDescendants(Long parentId, Map<Long, List<SysMenu>> childrenByParent,
                                       Set<Long> target, Set<Long> visited) {
        if (!visited.add(parentId)) {
            return;
        }
        for (SysMenu child : childrenByParent.getOrDefault(parentId, List.of())) {
            if (!Integer.valueOf(ENABLED).equals(child.getStatus())) {
                continue;
            }
            target.add(child.getId());
            addEnabledDescendants(child.getId(), childrenByParent, target, visited);
        }
    }

    private void revokeRoleUsers(Long roleId) {
        List<Long> userIds = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .select(SysUser::getId).eq(SysUser::getRoleId, roleId))
                .stream().map(SysUser::getId).toList();
        userIds.forEach(sessionRevoker::revokeAdminSessions);
    }

    private void revokeSuperAdmins() {
        roleMapper.selectList(new LambdaQueryWrapper<SysRole>().eq(SysRole::getSuperAdmin, 1))
                .forEach(role -> revokeRoleUsers(role.getId()));
    }
}
