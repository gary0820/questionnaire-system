package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.auth.api.dto.SysUserImportRowDTO;
import com.guizhou.survey.auth.api.dto.SysUserPageRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserUpdateRequestDTO;
import com.guizhou.survey.auth.api.vo.AreaAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.api.vo.SchoolAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.SysUserImportOrgReferenceVO;
import com.guizhou.survey.auth.api.vo.SysUserImportResultVO;
import com.guizhou.survey.auth.api.vo.SysUserPageVO;
import com.guizhou.survey.auth.api.vo.SysUserVO;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.service.OrgCatalogService;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.auth.support.AdminLoginSnapshotCache;
import com.guizhou.survey.auth.support.AdminLoginSnapshotSyncManager;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.auth.support.InitialPasswordPolicy;
import com.guizhou.survey.auth.support.RoleOrgPolicy;
import com.guizhou.survey.auth.service.SysUserService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.util.UuidUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.util.StringUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.time.LocalDateTime;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 后台账号维护。
 *
 * <p>全部是单表操作，按项目规约走 MyBatis-Plus，不写 XML、不写注解 SQL。
 *
 * <p>账号写操作会在数据库事务提交后维护登录快照；停用、改密和权限变化还会吊销会话。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserServiceImpl implements SysUserService {

    /** 初始化脚本内置的普通管理员账号，允许重置密码，但不允许删除。 */
    private static final String DEFAULT_NORMAL_ADMIN_USERNAME = "6103634496";
    /** 历史账号导出与导入留空时使用统一初始密码。 */
    private static final String DEFAULT_ACCOUNT_PASSWORD = "Aa123456";
    /** 单次导入上限；当前机构量级远低于此限制。 */
    private static final int MAX_IMPORT_ROWS = 5000;
    /** 登录名限制：避免空格、中文标点和不可见字符造成后续登录歧义。 */
    private static final Pattern IMPORT_USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{2,63}$");

    /** sys_user.status：1 启用 */
    private static final Integer STATUS_ENABLED = 1;

    /** sys_user.status：0 停用 */
    private static final Integer STATUS_DISABLED = 0;

    private final SysUserMapper sysUserMapper;
    private final SessionRevoker sessionRevoker;
    private final OrgScopeService orgScopeService;
    private final OrgCatalogService orgCatalog;
    private final InitialPasswordPolicy initialPasswordPolicy;
    private final RbacService rbacService;
    private final AdminLoginSnapshotCache adminLoginSnapshotCache;
    private final AdminLoginSnapshotSyncManager adminLoginSnapshotSyncManager;
    private final AfterCommitExecutor afterCommitExecutor;

    @Override
    public List<SysUserVO> list() {
        PermissionChecker.require(PermissionCodes.USER_VIEW);
        List<SysOrg> orgs = orgCatalog.listAll();
        List<SysUser> users = sysUserMapper.selectList(
                new LambdaQueryWrapper<SysUser>().orderByAsc(SysUser::getId));
        return toUserVOs(users, orgs);
    }

    @Override
    public SysUserPageVO page(SysUserPageRequestDTO dto) {
        PermissionChecker.require(PermissionCodes.USER_VIEW);
        SysUserPageRequestDTO query = dto == null ? new SysUserPageRequestDTO() : dto;
        int pageNo = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int pageSize = query.getSize() == null || query.getSize() < 1
                ? 10 : Math.min(query.getSize(), 100);
        String keyword = StringUtils.trimWhitespace(query.getKeyword());
        List<SysOrg> orgs = orgCatalog.listAll();

        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(query.getRoleId() != null, SysUser::getRoleId, query.getRoleId());
        if (query.getOrgId() != null) {
            wrapper.in(SysUser::getOrgId, descendantOrgIds(query.getOrgId(), orgs));
        }
        if (StringUtils.hasText(keyword)) {
            Set<Long> matchedOrgIds = new HashSet<>();
            for (SysOrg org : orgs) {
                if (org.getName() != null && org.getName().contains(keyword)) {
                    matchedOrgIds.add(org.getId());
                }
            }
            wrapper.and(value -> {
                value.like(SysUser::getUsername, keyword)
                        .or().like(SysUser::getRealName, keyword);
                if (!matchedOrgIds.isEmpty()) {
                    value.or().in(SysUser::getOrgId, matchedOrgIds);
                }
            });
        }
        wrapper.orderByAsc(SysUser::getId);

        Page<SysUser> request = new Page<>(pageNo, pageSize);
        Page<SysUser> result = sysUserMapper.selectPage(request, wrapper);
        long total = result.getTotal();
        long totalPages = (total + pageSize - 1) / pageSize;
        int actualPage = (int) Math.max(1, Math.min(pageNo, Math.max(1, totalPages)));
        if (actualPage != pageNo && total > 0) {
            request.setCurrent(actualPage);
            result = sysUserMapper.selectPage(request, wrapper);
        }

        SysUserPageVO vo = new SysUserPageVO();
        vo.setTotal(total);
        vo.setPage(actualPage);
        vo.setSize(pageSize);
        vo.setAssignedSchoolCount(assignedSchoolCount(orgs));
        vo.setList(toUserVOs(result.getRecords(), orgs));
        return vo;
    }

    @Override
    public SysUserImportResultVO importUsers(List<SysUserImportRowDTO> rows) {
        PermissionChecker.require(PermissionCodes.USER_IMPORT);
        if (rows == null || rows.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "文件中没有可导入的数据，请使用下载的模板填写");
        }
        if (rows.size() > MAX_IMPORT_ROWS) {
            throw new BizException(ResultCode.BIZ_ERROR, "单次最多导入 " + MAX_IMPORT_ROWS + " 行，请拆分文件");
        }

        SysUserImportResultVO result = new SysUserImportResultVO();
        result.setTotal(rows.size());
        List<SysOrg> organizations = orgCatalog.listAll();
        Map<String, List<SysOrg>> organizationsByCode = organizations.stream()
                .filter(org -> StringUtils.hasText(org.getCode()))
                .collect(Collectors.groupingBy(SysOrg::getCode, LinkedHashMap::new, Collectors.toList()));
        Map<ImportAdminType, SysRole> roles = resolveImportRoles();

        Set<String> usernames = rows.stream()
                .map(row -> normalizeImportUsername(row == null ? null : row.getUsername()))
                .filter(Objects::nonNull)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        Set<String> existingUsernames = new HashSet<>();
        if (!usernames.isEmpty()) {
            sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                            .select(SysUser::getId, SysUser::getUsername)
                            .in(SysUser::getUsername, usernames))
                    .forEach(user -> existingUsernames.add(user.getUsername().toLowerCase(Locale.ROOT)));
        }

        Set<Long> roleIds = roles.values().stream().map(SysRole::getId).collect(Collectors.toSet());
        Set<Long> orgIds = organizations.stream().map(SysOrg::getId).collect(Collectors.toSet());
        Set<String> existingOrgRoles = new HashSet<>();
        if (!roleIds.isEmpty() && !orgIds.isEmpty()) {
            sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                            .select(SysUser::getId, SysUser::getOrgId, SysUser::getRoleId)
                            .in(SysUser::getRoleId, roleIds)
                            .in(SysUser::getOrgId, orgIds))
                    .forEach(user -> existingOrgRoles.add(orgRoleKey(user.getOrgId(), user.getRoleId())));
        }

        Set<String> seenUsernames = new HashSet<>();
        Set<String> seenOrgRoles = new HashSet<>();
        List<SysUser> inserted = new ArrayList<>();
        for (int index = 0; index < rows.size(); index++) {
            SysUserImportRowDTO row = rows.get(index);
            Integer lineNo = row == null || row.getLineNo() == null ? index + 2 : row.getLineNo();
            String username = row == null ? null : normalizeImportUsername(row.getUsername());
            try {
                if (row == null) {
                    throw new BizException(ResultCode.BIZ_ERROR, "空行");
                }
                ImportAdminType adminType = ImportAdminType.resolve(row.getAdminType());
                String orgCode = required(row.getOrgCode(), "机构编码不能为空");
                SysOrg org = resolveImportOrg(organizationsByCode, adminType, orgCode, row.getOrgName());
                orgScopeService.requireActive(org.getId());
                SysRole role = roles.get(adminType);

                if (username == null) {
                    throw new BizException(ResultCode.BIZ_ERROR, "登录名不能为空");
                }
                if (!IMPORT_USERNAME_PATTERN.matcher(username).matches()) {
                    throw new BizException(ResultCode.BIZ_ERROR,
                            "登录名需为3~64位，以字母或数字开头，可包含字母、数字、点、下划线、短横线");
                }
                String usernameKey = username.toLowerCase(Locale.ROOT);
                if (!seenUsernames.add(usernameKey) || existingUsernames.contains(usernameKey)) {
                    throw new BizException(ResultCode.BIZ_ERROR, "登录名已存在或在本文件中重复");
                }
                String orgRoleKey = orgRoleKey(org.getId(), role.getId());
                if (!seenOrgRoles.add(orgRoleKey) || existingOrgRoles.contains(orgRoleKey)) {
                    throw new BizException(ResultCode.BIZ_ERROR,
                            "该机构已经存在同类型管理员账号");
                }

                String realName = optional(row.getRealName(), 64, "姓名");
                String password = optional(row.getPassword(), 32, "初始密码");
                if (password == null) {
                    password = DEFAULT_ACCOUNT_PASSWORD;
                } else if (password.length() < 6) {
                    throw new BizException(ResultCode.BIZ_ERROR, "初始密码长度需在6~32位之间");
                }
                int status = parseImportStatus(row.getStatus());

                SysUser user = new SysUser();
                user.setId(UuidUtils.nextId());
                user.setUsername(username);
                user.setRealName(realName);
                user.setPassword(password);
                user.setRole(Roles.ADMIN);
                user.setRoleId(role.getId());
                user.setOrgId(org.getId());
                user.setStatus(status);
                user.setMustChangePassword(initialPasswordPolicy.initialFlag());
                user.setPasswordChangedAt(LocalDateTime.now());
                try {
                    sysUserMapper.insert(user);
                } catch (DuplicateKeyException exception) {
                    String message = exception.getMessage() == null ? "" : exception.getMessage();
                    if (message.contains("uk_sys_user_username")) {
                        throw new BizException(ResultCode.BIZ_ERROR, "登录名已存在");
                    }
                    if (message.contains("uk_sys_user_org_role")) {
                        throw new BizException(ResultCode.BIZ_ERROR, "该机构已经存在同类型管理员账号");
                    }
                    throw new BizException(ResultCode.BIZ_ERROR, "账号与现有数据冲突，请刷新后重试");
                }
                inserted.add(user);
                result.addImported(adminType.label());
            } catch (BizException exception) {
                result.addError(lineNo, username, exception.getMessage());
            } catch (Exception exception) {
                log.error("[后台管理员导入] 单行写入失败 line={}", lineNo, exception);
                result.addError(lineNo, username, "导入失败，请检查该行数据");
            }
        }

        if (!inserted.isEmpty()) {
            adminLoginSnapshotCache.writeBatch(inserted.stream()
                    .map(AdminLoginSnapshotCache::snapshotOf).toList());
        }
        result.setMessage(buildImportMessage(result));
        log.info("[后台管理员导入] 文件行数={} 成功={} 市={} 区县={} 学校={} 失败={}",
                result.getTotal(), result.getImported(), result.getCityImported(),
                result.getCountyImported(), result.getSchoolImported(), result.getFailed());
        return result;
    }

    @Override
    public List<SysUserImportOrgReferenceVO> listImportOrgReferences() {
        PermissionChecker.require(PermissionCodes.USER_IMPORT);
        List<SysOrg> organizations = orgCatalog.listAll();
        Map<Long, SysOrg> byId = organizations.stream()
                .collect(Collectors.toMap(SysOrg::getId, org -> org));
        List<SysUserImportOrgReferenceVO> references = new ArrayList<>();
        for (SysOrg org : organizations) {
            ImportAdminType type = ImportAdminType.fromOrgType(org.getType());
            if (type == null) {
                continue;
            }
            try {
                orgScopeService.requireActive(org.getId());
            } catch (BizException exception) {
                continue;
            }
            String city = ancestorName(org, byId, "city");
            String county = "county".equals(org.getType()) ? org.getName()
                    : ancestorName(org, byId, "county");
            String school = "school".equals(org.getType()) ? org.getName() : null;
            if ("city".equals(org.getType())) {
                city = org.getName();
            }
            references.add(new SysUserImportOrgReferenceVO(type.label(), org.getCode(), org.getName(),
                    city, county, school));
        }
        references.sort(Comparator.comparingInt((SysUserImportOrgReferenceVO row) ->
                            ImportAdminType.resolveForReference(row.getAdminType()))
                    .thenComparing(row -> Objects.toString(row.getCity(), ""))
                    .thenComparing(row -> Objects.toString(row.getCounty(), ""))
                    .thenComparing(row -> Objects.toString(row.getSchool(), ""))
                    .thenComparing(SysUserImportOrgReferenceVO::getOrgCode));
        return references;
    }

    private Map<ImportAdminType, SysRole> resolveImportRoles() {
        Map<ImportAdminType, SysRole> roles = new java.util.EnumMap<>(ImportAdminType.class);
        for (ImportAdminType type : ImportAdminType.values()) {
            SysRole role = rbacService.findEnabledRoleByKey(type.roleKey());
            if (role == null) {
                throw new BizException(ResultCode.BIZ_ERROR,
                        "系统缺少启用的" + type.label() + "角色，请先执行管理员导入升级脚本");
            }
            DataScope expectedScope = type == ImportAdminType.SCHOOL
                    ? DataScope.ORG_ONLY : DataScope.ORG_AND_DESCENDANTS;
            if (DataScope.fromCode(role.getDataScope()) != expectedScope) {
                throw new BizException(ResultCode.BIZ_ERROR,
                        type.label() + "角色的数据范围配置不正确，请先修正角色配置");
            }
            roles.put(type, role);
        }
        return roles;
    }

    private SysOrg resolveImportOrg(Map<String, List<SysOrg>> organizationsByCode,
                                    ImportAdminType adminType, String orgCode, String expectedName) {
        List<SysOrg> codeMatches = organizationsByCode.getOrDefault(orgCode, List.of());
        List<SysOrg> typeMatches = codeMatches.stream()
                .filter(org -> adminType.orgType().equals(org.getType()))
                .toList();
        if (typeMatches.isEmpty()) {
            if (codeMatches.isEmpty()) {
                throw new BizException(ResultCode.BIZ_ERROR, "机构编码不存在：" + orgCode);
            }
            String actualTypes = codeMatches.stream().map(SysOrg::getType).distinct()
                    .map(this::orgTypeLabel).collect(Collectors.joining("、"));
            throw new BizException(ResultCode.BIZ_ERROR,
                    "机构编码 " + orgCode + " 对应的是" + actualTypes + "机构，与管理员类型不匹配");
        }
        if (typeMatches.size() > 1) {
            throw new BizException(ResultCode.BIZ_ERROR, "机构编码不唯一，请联系管理员检查 sys_org");
        }
        SysOrg org = typeMatches.getFirst();
        String orgName = optional(expectedName, 120, "机构名称");
        if (orgName != null && !orgName.equals(org.getName())) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "机构名称与编码不匹配，编码对应的机构是：" + org.getName());
        }
        return org;
    }

    private String ancestorName(SysOrg org, Map<Long, SysOrg> byId, String type) {
        SysOrg current = org;
        Set<Long> visited = new HashSet<>();
        while (current != null && visited.add(current.getId())) {
            if (type.equals(current.getType())) {
                return current.getName();
            }
            current = current.getParentId() == null ? null : byId.get(current.getParentId());
        }
        return null;
    }

    private String orgTypeLabel(String orgType) {
        return switch (orgType) {
            case "city" -> "市";
            case "county" -> "区县";
            case "school" -> "学校";
            default -> orgType;
        };
    }

    private String orgRoleKey(Long orgId, Long roleId) {
        return String.valueOf(orgId) + ':' + roleId;
    }

    private String normalizeImportUsername(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String required(String value, String message) {
        String cleaned = StringUtils.hasText(value) ? value.trim() : null;
        if (cleaned == null) {
            throw new BizException(ResultCode.BIZ_ERROR, message);
        }
        return cleaned;
    }

    private String optional(String value, int maxLength, String fieldName) {
        String cleaned = StringUtils.hasText(value) ? value.trim() : null;
        if (cleaned != null && cleaned.length() > maxLength) {
            throw new BizException(ResultCode.BIZ_ERROR, fieldName + "最长 " + maxLength + " 位");
        }
        return cleaned;
    }

    private int parseImportStatus(String value) {
        String status = StringUtils.hasText(value) ? value.trim().toLowerCase(Locale.ROOT) : null;
        if (status == null || "1".equals(status) || "启用".equals(status)) {
            return STATUS_ENABLED;
        }
        if ("0".equals(status) || "停用".equals(status)) {
            return STATUS_DISABLED;
        }
        throw new BizException(ResultCode.BIZ_ERROR, "状态只能填写 1/启用 或 0/停用");
    }

    private String buildImportMessage(SysUserImportResultVO result) {
        String message = "成功新增 " + result.getImported() + " 个账号（市 "
                + result.getCityImported() + "、区县 " + result.getCountyImported()
                + "、学校 " + result.getSchoolImported() + "）";
        if (result.getFailed() > 0) {
            message += "；失败 " + result.getFailed() + " 行，请按行号修正后重新导入";
        }
        return message;
    }

    private enum ImportAdminType {
        CITY("市管理员", RoleOrgPolicy.CITY_ADMIN_ROLE_KEY, "city"),
        COUNTY("区县管理员", RoleOrgPolicy.COUNTY_ADMIN_ROLE_KEY, "county"),
        SCHOOL("学校管理员", RoleOrgPolicy.SCHOOL_ADMIN_ROLE_KEY, "school");

        private final String label;
        private final String roleKey;
        private final String orgType;

        ImportAdminType(String label, String roleKey, String orgType) {
            this.label = label;
            this.roleKey = roleKey;
            this.orgType = orgType;
        }

        String label() {
            return label;
        }

        String roleKey() {
            return roleKey;
        }

        String orgType() {
            return orgType;
        }

        static ImportAdminType resolve(String value) {
            if (!StringUtils.hasText(value)) {
                throw new BizException(ResultCode.BIZ_ERROR, "管理员类型不能为空");
            }
            String normalized = value.trim().toLowerCase(Locale.ROOT);
            return switch (normalized) {
                case "市管理员", "市级管理员", "市", "city", "city_admin" -> CITY;
                case "区县管理员", "县级管理员", "区县", "县", "county", "county_admin" -> COUNTY;
                case "学校管理员", "校级管理员", "学校", "school", "school_admin" -> SCHOOL;
                default -> throw new BizException(ResultCode.BIZ_ERROR,
                        "管理员类型只能填写：市管理员、区县管理员、学校管理员");
            };
        }

        static ImportAdminType fromOrgType(String orgType) {
            for (ImportAdminType type : values()) {
                if (type.orgType.equals(orgType)) {
                    return type;
                }
            }
            return null;
        }

        static int resolveForReference(String label) {
            for (int index = 0; index < values().length; index++) {
                if (values()[index].label.equals(label)) {
                    return index;
                }
            }
            return Integer.MAX_VALUE;
        }
    }

    @Override
    public LoginSyncTaskVO startLoginSnapshotSync() {
        PermissionChecker.require(PermissionCodes.USER_SYNC);
        return adminLoginSnapshotSyncManager.start();
    }

    @Override
    public LoginSyncTaskVO getLoginSnapshotSyncTask(String taskId) {
        PermissionChecker.require(PermissionCodes.USER_SYNC);
        return adminLoginSnapshotSyncManager.get(taskId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SysUserUpdateRequestDTO dto) {
        PermissionChecker.require(PermissionCodes.USER_EDIT);
        SysUser existing = requireUser(id);
        SysRole role = rbacService.requireEnabledRole(dto.getRoleId());
        LoginUser current = UserContext.require();
        if (id.equals(current.getUserId()) && Boolean.TRUE.equals(current.getSuperAdmin())
                && !Integer.valueOf(1).equals(role.getSuperAdmin())) {
            throw new BizException(ResultCode.BIZ_ERROR, "不能取消当前登录账号的超级管理员身份");
        }
        Long orgId = requireOrgForRole(role, dto.getOrgId());
        requireAvailableOrg(orgId, role.getId(), id);
        // 用 LambdaUpdateWrapper 显式 set，而不是 updateById 传实体：
        // 实体走 NOT_NULL 策略，null 字段会被跳过 —— "把姓名清空"就永远不生效
        int updated;
        try {
            updated = sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                    .eq(SysUser::getId, id)
                    .set(SysUser::getRealName,
                            StringUtils.hasText(dto.getRealName()) ? dto.getRealName().trim() : null)
                    .set(SysUser::getRole, Roles.ADMIN)
                    .set(SysUser::getRoleId, role.getId())
                    .set(SysUser::getOrgId, orgId));
        } catch (DuplicateKeyException exception) {
            // 预检后仍可能有其他管理员抢先绑定，失败时不吊销原会话。
            throw new BizException(ResultCode.BIZ_ERROR, "该机构已分配相同角色账号，请选择其他机构或角色");
        }
        ensureUpdated(updated);
        boolean scopeChanged = !role.getId().equals(existing.getRoleId())
                || !Objects.equals(orgId, existing.getOrgId());
        existing.setRealName(StringUtils.hasText(dto.getRealName()) ? dto.getRealName().trim() : null);
        existing.setRole(Roles.ADMIN);
        existing.setRoleId(role.getId());
        existing.setOrgId(orgId);
        afterCommitExecutor.execute(() -> {
            adminLoginSnapshotCache.put(AdminLoginSnapshotCache.snapshotOf(existing));
            if (scopeChanged) {
                sessionRevoker.revokeAdminSessions(id);
            }
        });
        log.info("[后台账号编辑] id={} roleId={}", id, role.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        PermissionChecker.require(PermissionCodes.USER_STATUS);
        if (!STATUS_ENABLED.equals(status) && !STATUS_DISABLED.equals(status)) {
            throw new BizException(ResultCode.BIZ_ERROR, "状态只能是 1（启用）或 0（停用）");
        }
        // 不许停用自己：管理员一失手就把自己锁在门外，只能进库改回来。
        // 判定要看 role —— sys_user.id 与 exam_user.id 会重号，
        // 光比 id 会把同号的答卷者误判成"自己"
        LoginUser current = UserContext.get();
        if (STATUS_DISABLED.equals(status) && current != null
                && id.equals(current.getUserId()) && !Roles.EXAMINEE.equals(current.getRole())) {
            throw new BizException(ResultCode.BIZ_ERROR, "不能停用当前登录的账号");
        }

        SysUser user = requireUser(id);
        int updated = sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .set(SysUser::getStatus, status));
        ensureUpdated(updated);
        user.setStatus(status);
        afterCommitExecutor.execute(() -> {
            adminLoginSnapshotCache.put(AdminLoginSnapshotCache.snapshotOf(user));
            if (STATUS_DISABLED.equals(status)) {
                sessionRevoker.revokeAdminSessions(id);
            }
        });
        log.info("[后台账号启停] id={} status={}", id, status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id, String rawPassword) {
        PermissionChecker.require(PermissionCodes.USER_RESET);
        SysUser user = requireUser(id);
        int mustChangePassword = initialPasswordPolicy.initialFlag();
        java.time.LocalDateTime changedAt = java.time.LocalDateTime.now();
        int updated = sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .set(SysUser::getPassword, rawPassword)
                .set(SysUser::getMustChangePassword, mustChangePassword)
                .set(SysUser::getPasswordChangedAt, changedAt));
        ensureUpdated(updated);
        user.setPassword(rawPassword);
        user.setMustChangePassword(mustChangePassword);
        user.setPasswordChangedAt(changedAt);
        afterCommitExecutor.execute(() -> {
            adminLoginSnapshotCache.put(AdminLoginSnapshotCache.snapshotOf(user));
            sessionRevoker.revokeAdminSessions(id);
        });
        // 只记 id，不记密码：日志会被收集、转发、长期留存
        log.info("[后台账号重置密码] id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchDelete(List<Long> ids) {
        PermissionChecker.require(PermissionCodes.USER_REMOVE);
        Set<Long> uniqueIds = new HashSet<>(ids == null ? List.of() : ids);
        uniqueIds.remove(null);
        if (uniqueIds.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "请选择要删除的账号");
        }
        Long currentUserId = UserContext.require().getUserId();
        if (uniqueIds.contains(currentUserId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "不能删除当前登录账号");
        }
        List<SysUser> users = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .in(SysUser::getId, uniqueIds));
        if (users.size() != uniqueIds.size()) {
            throw new BizException(ResultCode.BIZ_ERROR, "包含不存在或已变化的账号，请刷新后重试");
        }
        boolean containsDefaultNormalAdmin = users.stream()
                .anyMatch(user -> DEFAULT_NORMAL_ADMIN_USERNAME.equals(user.getUsername()));
        if (containsDefaultNormalAdmin) {
            throw new BizException(ResultCode.FORBIDDEN, "默认普通管理员账号不能被删除");
        }
        Set<Long> roleIds = users.stream().map(SysUser::getRoleId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        for (Long roleId : roleIds) {
            SysRole role = rbacService.findRole(roleId);
            if (role != null && Integer.valueOf(1).equals(role.getSuperAdmin())) {
                throw new BizException(ResultCode.FORBIDDEN, "不能删除超级管理员账号");
            }
        }
        int deleted = sysUserMapper.deleteBatchIds(uniqueIds);
        List<String> usernames = users.stream().map(SysUser::getUsername).toList();
        afterCommitExecutor.execute(() -> {
            adminLoginSnapshotCache.deleteAll(usernames);
            uniqueIds.forEach(sessionRevoker::revokeAdminSessions);
        });
        log.info("[后台账号批量删除] actor={} count={}", currentUserId, deleted);
        return deleted;
    }

    @Override
    public List<SchoolAccountExportRowVO> listSchoolAccountsForExport() {
        PermissionChecker.require(PermissionCodes.USER_DOWNLOAD);
        List<SysOrg> organizations = orgCatalog.listAll();
        Map<Long, SysOrg> byId = organizations.stream()
                .collect(Collectors.toMap(SysOrg::getId, org -> org));
        List<SysUser> users = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                // 只取导出需要的列；避免把密码等无关字段搬进导出链路。
                .select(SysUser::getId, SysUser::getOrgId, SysUser::getRoleId,
                        SysUser::getUsername)
                .orderByAsc(SysUser::getOrgId).orderByAsc(SysUser::getUsername));

        // 角色只有几行，一次批量取全。此前在 filter 和 map 中各调一次 findRole，
        // 7000+ 学校账号会放大成一万多次 selectById，这是导出超时的直接原因。
        Map<Long, SysRole> rolesById = rbacService.findRolesByIds(users.stream()
                .map(SysUser::getRoleId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));

        List<SchoolAccountExportRowVO> rows = new ArrayList<>();
        for (SysUser user : users) {
            SysOrg org = user.getOrgId() == null ? null : byId.get(user.getOrgId());
            if (org == null || !"school".equals(org.getType())) {
                continue;
            }
            SysRole role = rolesById.get(user.getRoleId());
            if (role == null
                    || Integer.valueOf(1).equals(role.getSuperAdmin())
                    || !RoleOrgPolicy.SCHOOL_ADMIN_ROLE_KEY.equals(role.getRoleKey())) {
                continue;
            }
            rows.add(toSchoolExportRow(user, byId));
        }
        log.info("[学校账号导出] 账号 {} 行，角色 {} 个，命中学校账号 {} 行",
                users.size(), rolesById.size(), rows.size());
        return rows;
    }

    private SchoolAccountExportRowVO toSchoolExportRow(SysUser user, Map<Long, SysOrg> byId) {
        SysOrg school = byId.get(user.getOrgId());
        String city = null;
        String county = null;
        SysOrg current = school == null ? null : byId.get(school.getParentId());
        while (current != null) {
            if ("county".equals(current.getType())) {
                county = current.getName();
            } else if ("city".equals(current.getType())) {
                city = current.getName();
            }
            current = byId.get(current.getParentId());
        }
        return new SchoolAccountExportRowVO(city, county, school == null ? "" : school.getName(),
                user.getUsername(), DEFAULT_ACCOUNT_PASSWORD);
    }

    @Override
    public List<AreaAccountExportRowVO> listCityAccountsForExport() {
        return listAreaAccountsForExport("city");
    }

    @Override
    public List<AreaAccountExportRowVO> listCountyAccountsForExport() {
        return listAreaAccountsForExport("county");
    }

    private List<AreaAccountExportRowVO> listAreaAccountsForExport(String orgType) {
        PermissionChecker.require(PermissionCodes.USER_DOWNLOAD);
        List<SysOrg> organizations = orgCatalog.listAll();
        Map<Long, SysOrg> byId = organizations.stream()
                .collect(Collectors.toMap(SysOrg::getId, org -> org));
        List<SysUser> users = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .select(SysUser::getId, SysUser::getOrgId, SysUser::getRoleId,
                        SysUser::getUsername, SysUser::getRealName)
                .orderByAsc(SysUser::getOrgId).orderByAsc(SysUser::getUsername));
        Map<Long, SysRole> rolesById = rbacService.findRolesByIds(users.stream()
                .map(SysUser::getRoleId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));

        List<AreaAccountExportRowVO> rows = new ArrayList<>();
        for (SysUser user : users) {
            SysOrg org = user.getOrgId() == null ? null : byId.get(user.getOrgId());
            if (org == null || !orgType.equals(org.getType())) {
                continue;
            }
            SysRole role = rolesById.get(user.getRoleId());
            if (role == null || Integer.valueOf(1).equals(role.getSuperAdmin())) {
                continue;
            }
            String city = null;
            String county = null;
            if ("city".equals(orgType)) {
                city = org.getName();
            } else {
                county = org.getName();
                SysOrg parent = byId.get(org.getParentId());
                if (parent != null && "city".equals(parent.getType())) {
                    city = parent.getName();
                }
            }
            rows.add(new AreaAccountExportRowVO(city, county, org.getName(), user.getUsername(),
                    user.getRealName(), role.getRoleName(), DEFAULT_ACCOUNT_PASSWORD));
        }
        log.info("[{}账号导出] 账号 {} 行，角色 {} 个，命中账号 {} 行",
                "city".equals(orgType) ? "市" : "区县", users.size(), rolesById.size(), rows.size());
        return rows;
    }

    /** 停用账号也仍占用机构；编辑时排除当前账号，不误报自身绑定。 */
    private void requireAvailableOrg(Long orgId, Long roleId, Long exceptUserId) {
        if (orgId == null) { return; }
        Long occupied = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getOrgId, orgId).eq(SysUser::getRoleId, roleId)
                .ne(exceptUserId != null, SysUser::getId, exceptUserId));
        if (occupied != null && occupied > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "该机构已分配相同角色账号，请选择其他机构或角色");
        }
    }

    private Long requireOrgForRole(SysRole role, Long orgId) {
        if (DataScope.fromCode(role.getDataScope()) == DataScope.ALL) {
            return null;
        }
        SysOrg org = orgScopeService.requireActive(orgId);
        RoleOrgPolicy.requireCompatible(role, org);
        return orgId;
    }

    /** 按 id 取后台账号，取不到就抛业务异常（编辑 / 启停 / 重置密码共用）。 */
    private SysUser requireUser(Long id) {
        SysUser user = (id == null) ? null : sysUserMapper.selectById(id);
        if (user == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号不存在，可能已被删除");
        }
        return user;
    }

    private void ensureUpdated(int updated) {
        if (updated == 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号不存在，可能已被删除");
        }
    }

    private List<SysUserVO> toUserVOs(List<SysUser> users, List<SysOrg> orgs) {
        Map<Long, String> orgNames = new HashMap<>();
        orgs.forEach(org -> orgNames.put(org.getId(), org.getName()));
        Map<Long, SysRole> roles = rbacService.findRolesByIds(
                users.stream().map(SysUser::getRoleId).toList());
        return users.stream().map(user -> {
            SysUserVO vo = new SysUserVO(user.getId(), user.getUsername(), user.getRealName(),
                    user.getRole(), user.getStatus(), user.getCreateTime());
            vo.setRoleId(user.getRoleId());
            SysRole role = roles.get(user.getRoleId());
            if (role != null) {
                vo.setRoleKey(role.getRoleKey());
                vo.setRoleName(role.getRoleName());
            }
            vo.setOrgId(user.getOrgId());
            vo.setMustChangePassword(
                    initialPasswordPolicy.requiresChange(user.getMustChangePassword()) ? 1 : 0);
            vo.setLastLoginAt(user.getLastLoginAt());
            if (user.getOrgId() != null) {
                vo.setOrgName(orgNames.getOrDefault(user.getOrgId(), "机构不存在"));
            }
            return vo;
        }).toList();
    }

    private Set<Long> descendantOrgIds(Long rootId, List<SysOrg> orgs) {
        Map<Long, SysOrg> byId = new HashMap<>();
        Map<Long, List<SysOrg>> childrenByParent = new HashMap<>();
        for (SysOrg org : orgs) {
            byId.put(org.getId(), org);
            if (org.getParentId() != null) {
                childrenByParent.computeIfAbsent(org.getParentId(), key -> new ArrayList<>())
                        .add(org);
            }
        }
        if (!byId.containsKey(rootId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "筛选机构不存在");
        }
        Set<Long> ids = new HashSet<>();
        ArrayDeque<Long> pending = new ArrayDeque<>();
        pending.add(rootId);
        while (!pending.isEmpty()) {
            Long id = pending.removeFirst();
            if (!ids.add(id)) {
                continue;
            }
            childrenByParent.getOrDefault(id, List.of())
                    .forEach(child -> pending.addLast(child.getId()));
        }
        return ids;
    }

    private long assignedSchoolCount(List<SysOrg> orgs) {
        Set<Long> schoolIds = orgs.stream()
                .filter(org -> "school".equals(org.getType()))
                .map(SysOrg::getId)
                .collect(Collectors.toSet());
        if (schoolIds.isEmpty()) {
            return 0L;
        }
        return sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .select(SysUser::getOrgId)
                        .isNotNull(SysUser::getOrgId)
                        .groupBy(SysUser::getOrgId))
                .stream().map(SysUser::getOrgId).filter(schoolIds::contains).distinct().count();
    }
}
