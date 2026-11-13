package com.guizhou.survey.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.SysOrgVO;
import com.guizhou.survey.auth.api.vo.OrgSyncResultVO;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.support.AdminLoginSnapshotCache;
import com.guizhou.survey.auth.support.ScopedSchoolCache;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 机构、有效祖先和学校归属统一解析，没有可信归属就拒绝。@author survey @since 2026-11-10 */
@Service
@RequiredArgsConstructor
public class OrgScopeService {
    private final SysUserMapper userMapper;
    private final com.guizhou.survey.auth.mapper.SysRoleMapper roleMapper;
    private final com.guizhou.survey.auth.mapper.SysRoleOrgMapper roleOrgMapper;
    private final OrgCatalogService orgCatalog;
    private final RbacService rbacService;
    private final AdminLoginSnapshotCache adminLoginSnapshotCache;
    private final ScopedSchoolCache scopedSchoolCache;

    /** 核验机构及完整祖先链，阻止停用祖先或异常环扩大范围。 */
    public SysOrg requireActive(Long id) {
        if (id == null) {
            throw new BizException(ResultCode.FORBIDDEN, "账号尚未绑定有效机构");
        }
        return orgCatalog.requireActive(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public OrgSyncResultVO syncOrganizationTree() {
        return orgCatalog.syncFromExaminees();
    }

    /** 原用户必须仍存在且角色、机构与可信会话一致。 */
    public void requireCurrent() {
        LoginUser actor = UserContext.require();
        AdminLoginSnapshotCache.Snapshot cached = adminLoginSnapshotCache.get(actor.getUsername());
        Long roleId;
        Long orgId;
        Integer status;
        if (cached != null) {
            roleId = cached.getRoleId();
            orgId = cached.getOrgId();
            status = cached.getStatus();
        } else {
            SysUser current = userMapper.selectById(actor.getUserId());
            if (current != null) {
                adminLoginSnapshotCache.putIfAbsent(AdminLoginSnapshotCache.snapshotOf(current));
            }
            roleId = current == null ? null : current.getRoleId();
            orgId = current == null ? null : current.getOrgId();
            status = current == null ? null : current.getStatus();
        }
        SysRole role = rbacService.findRole(roleId);
        if (!Integer.valueOf(1).equals(status)
                || role == null || !Integer.valueOf(1).equals(role.getStatus())
                || !Objects.equals(roleId, actor.getRoleId())
                || !Objects.equals(orgId, actor.getOrgId())) {
            throw new BizException(ResultCode.FORBIDDEN, "账号归属或权限已改变，请重新登录");
        }
        DataScope dataScope = DataScope.fromCode(role.getDataScope());
        if (dataScope != DataScope.ALL) {
            requireActive(orgId);
        }
        if (dataScope == DataScope.CUSTOM_ORG_SUBTREE) {
            List<Long> targets = roleOrgMapper.selectList(new LambdaQueryWrapper<com.guizhou.survey.auth.entity.SysRoleOrg>()
                            .eq(com.guizhou.survey.auth.entity.SysRoleOrg::getRoleId, role.getId()))
                    .stream().map(com.guizhou.survey.auth.entity.SysRoleOrg::getOrgId).toList();
            if (targets.isEmpty()) {
                throw new BizException(ResultCode.FORBIDDEN, "自定义数据范围尚未配置机构");
            }
            targets.forEach(this::requireActive);
        }
    }

    /** 只返回授权子树，不返回上级及其他辖区。 */
    public List<SysOrgVO> tree() {
        requireCurrent();
        LoginUser actor = UserContext.require();
        List<SysOrg> all = orgCatalog.listAll();
        Map<Long, SysOrg> byId = new HashMap<>();
        all.forEach(org -> byId.put(org.getId(), org));
        SysRole role = actor.getRoleId() == null ? null : roleMapper.selectById(actor.getRoleId());
        if (role == null) {
            throw new BizException(ResultCode.FORBIDDEN, "角色不存在，请重新登录");
        }
        Set<Long> customRoots = customRoots(role);
        return all.stream().filter(org -> canAccessOrg(org, actor, role, byId, customRoots))
                .map(org -> new SysOrgVO(org.getId(), org.getParentId(), org.getType(),
                        org.getCode(), org.getName(), org.getStatus())).toList();
    }

    /** 同地区同校名存在多个机构时整次请求拒绝，不猜测学校身份。 */
    public List<SchoolScopeVO> schools() {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        return schoolsForScope();
    }

    /**
     * 返回当前账号数据范围内的学校，不额外要求报表权限。
     * 名单管理使用本方法；所有返回项仍然经过角色、机构归属和同名歧义校验。
     */
    public List<SchoolScopeVO> schoolsForScope() {
        requireCurrent();
        LoginUser actor = UserContext.require();
        List<SchoolScopeVO> cached = scopedSchoolCache.get(actor);
        if (cached != null) {
            return cached;
        }
        SysRole actorRole = rbacService.findRole(actor.getRoleId());
        if (actorRole == null) {
            throw new BizException(ResultCode.FORBIDDEN, "角色不存在，请重新登录");
        }
        DataScope scope = DataScope.fromCode(actorRole.getDataScope());
        if (scope == DataScope.ORG_ONLY) {
            SchoolScopeVO school = orgOnlySchool(actor);
            List<SchoolScopeVO> result = List.of(school);
            scopedSchoolCache.put(actor, result);
            return result;
        }

        OrgCatalogService.OrgSnapshot snapshot = orgCatalog.snapshot();
        Map<Long, SysOrg> byId = snapshot.byId();
        Set<Long> customRoots = customRoots(actorRole);
        List<SchoolScopeVO> selected = new ArrayList<>();
        for (SysOrg school : snapshot.organizations()) {
            if (!"school".equals(school.getType())
                    || !canAccessOrg(school, actor, actorRole, byId, customRoots)) {
                continue;
            }
            SchoolScopeVO resolved = resolveSchool(school, byId, snapshot);
            selected.add(resolved);
        }
        List<SchoolScopeVO> result = List.copyOf(selected);
        scopedSchoolCache.put(actor, result);
        return result;
    }

    /** 学校管理员 ORG_ONLY 是 7000 账号登录的主路径，只走缓存快照上的 O(1) 查找。 */
    private SchoolScopeVO orgOnlySchool(LoginUser actor) {
        OrgCatalogService.OrgSnapshot snapshot = orgCatalog.snapshot();
        SysOrg school = snapshot.byId().get(actor.getOrgId());
        if (school == null || !"school".equals(school.getType())) {
            throw new BizException(ResultCode.FORBIDDEN, "账号未绑定有效学校");
        }
        return resolveSchool(school, snapshot.byId(), snapshot);
    }

    private SchoolScopeVO resolveSchool(SysOrg school, Map<Long, SysOrg> byId,
                                        OrgCatalogService.OrgSnapshot snapshot) {
        String city = null;
        String county = null;
        SysOrg parent = school;
        Set<Long> seen = new HashSet<>();
        boolean active = true;
        while (parent != null && seen.add(parent.getId())) {
            active &= Integer.valueOf(1).equals(parent.getStatus());
            if ("city".equals(parent.getType())) {
                city = parent.getName();
            }
            if ("county".equals(parent.getType())) {
                county = parent.getName();
            }
            if (parent.getParentId() == null) {
                active &= "province".equals(parent.getType());
                break;
            }
            parent = byId.get(parent.getParentId());
        }
        active &= parent != null && parent.getParentId() == null;
        if (!active) {
            throw new BizException(ResultCode.FORBIDDEN, "授权学校归属异常或机构已停用");
        }
        if (snapshot.schoolIdentityCounts().getOrDefault(
                identity(city, county, school.getName()), 0) > 1) {
            throw new BizException(ResultCode.FORBIDDEN,
                    "存在同地区同名学校，需确认学校编码映射后才能查询");
        }
        return new SchoolScopeVO(school.getId(), city, county, school.getName(), null);
    }

    private String identity(String city, String county, String school) {
        return String.valueOf(city) + '\u0000' + String.valueOf(county) + '\u0000' + String.valueOf(school);
    }

    /** 父链判断在树展示、学校过滤共用。 */
    private boolean descendsFrom(SysOrg org, Long ancestor, Map<Long, SysOrg> byId) {
        Set<Long> visited = new HashSet<>();
        SysOrg node = org;
        while (node != null && visited.add(node.getId())) {
            if (node.getId().equals(ancestor)) { return true; }
            node = node.getParentId() == null ? null : byId.get(node.getParentId());
        }
        return false;
    }

    private Set<Long> customRoots(SysRole role) {
        if (DataScope.fromCode(role.getDataScope()) != DataScope.CUSTOM_ORG_SUBTREE) {
            return Set.of();
        }
        return roleOrgMapper.selectList(new LambdaQueryWrapper<com.guizhou.survey.auth.entity.SysRoleOrg>()
                        .eq(com.guizhou.survey.auth.entity.SysRoleOrg::getRoleId, role.getId()))
                .stream().map(com.guizhou.survey.auth.entity.SysRoleOrg::getOrgId)
                .collect(java.util.stream.Collectors.toSet());
    }

    private boolean canAccessOrg(SysOrg org, LoginUser actor, SysRole role,
                                 Map<Long, SysOrg> byId, Set<Long> customRoots) {
        DataScope dataScope = DataScope.fromCode(role.getDataScope());
        if (dataScope == DataScope.ALL) {
            return true;
        }
        if (dataScope == DataScope.ORG_ONLY) {
            return Objects.equals(org.getId(), actor.getOrgId());
        }
        if (dataScope == DataScope.CUSTOM_ORG_SUBTREE) {
            return customRoots.stream().anyMatch(root -> descendsFrom(org, root, byId));
        }
        return descendsFrom(org, actor.getOrgId(), byId);
    }

}
