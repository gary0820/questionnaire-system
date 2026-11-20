package com.guizhou.survey.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.vo.OrgSyncResultVO;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.entity.SysRoleOrg;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.ScopedUserMapper;
import com.guizhou.survey.auth.mapper.SysOrgMapper;
import com.guizhou.survey.auth.mapper.SysRoleOrgMapper;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.mapper.model.ExamineeOrgRow;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 机构目录：后台维护在 sys_org，学校数据由管理员从 exam_user 主动同步。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class OrgCatalogService {
    private static final String PROVINCE_NAME = "贵州省";
    private static final String PROVINCE_CODE = "province:guizhou";
    private static final int ORG_INSERT_BATCH_SIZE = 1000;
    private static final String CACHE_VERSION_KEY = "survey:auth:org-catalog:version";

    private final SysOrgMapper orgMapper;
    private final SysUserMapper userMapper;
    private final SysRoleOrgMapper roleOrgMapper;
    private final ScopedUserMapper scopedUserMapper;
    private final StringRedisTemplate redis;
    private final AfterCommitExecutor afterCommitExecutor;
    private final Object cacheLock = new Object();
    private volatile OrgSnapshot cachedSnapshot;

    /**
     * 只读取已同步的机构目录，不再实时扫描 exam_user。
     *
     * @return 按层级和排序号排列的机构
     */
    public List<SysOrg> listAll() {
        return snapshot().organizations();
    }

    /** 当前机构快照：列表 + 主键索引，避免每次学校范围计算都重复建 Map。 */
    public OrgSnapshot snapshot() {
        String version = readVersion();
        OrgSnapshot current = cachedSnapshot;
        if (current != null && current.version().equals(version)) {
            return current;
        }
        synchronized (cacheLock) {
            current = cachedSnapshot;
            if (current != null && current.version().equals(version)) {
                return current;
            }
            List<SysOrg> organizations = orgMapper.selectList(new LambdaQueryWrapper<SysOrg>()
                    .orderByAsc(SysOrg::getSortNo)
                    .orderByAsc(SysOrg::getId));
            Map<Long, SysOrg> byId = organizations.stream().collect(
                    java.util.stream.Collectors.toUnmodifiableMap(SysOrg::getId, org -> org));
            Map<String, Integer> identities = new LinkedHashMap<>();
            for (SysOrg org : organizations) {
                if (!"school".equals(org.getType())) {
                    continue;
                }
                String city = null;
                String county = null;
                SysOrg node = org;
                Set<Long> seen = new HashSet<>();
                while (node != null && seen.add(node.getId())) {
                    if ("city".equals(node.getType())) {
                        city = node.getName();
                    } else if ("county".equals(node.getType())) {
                        county = node.getName();
                    }
                    node = node.getParentId() == null ? null : byId.get(node.getParentId());
                }
                identities.merge(identity(city, county, org.getName()), 1, Integer::sum);
            }
            OrgSnapshot loaded = new OrgSnapshot(version, List.copyOf(organizations), byId,
                    Map.copyOf(identities));
            cachedSnapshot = loaded;
            return loaded;
        }
    }

    public SysOrg findById(Long id) {
        return id == null ? null : snapshot().byId().get(id);
    }

    public int schoolIdentityCount(String city, String county, String school) {
        return snapshot().schoolIdentityCounts().getOrDefault(identity(city, county, school), 0);
    }

    private static String identity(String city, String county, String school) {
        return String.valueOf(city) + '\u0000' + String.valueOf(county) + '\u0000' + String.valueOf(school);
    }

    /**
     * 校验机构存在且完整祖先链均启用。
     *
     * @param id 机构 ID
     * @return 对应机构
     */
    public SysOrg requireActive(Long id) {
        return requireActive(id, snapshot().byId());
    }

    /**
     * 一次加载机构目录后批量校验启用状态，避免逐机构扫描整张表。
     *
     * @param ids 待校验机构 ID
     * @return 按入参顺序返回的启用机构
     */
    public Map<Long, SysOrg> requireActiveAll(Collection<Long> ids) {
        Map<Long, SysOrg> byId = snapshot().byId();
        Map<Long, SysOrg> result = new LinkedHashMap<>();
        for (Long id : ids) {
            result.put(id, requireActive(id, byId));
        }
        return result;
    }

    private SysOrg requireActive(Long id, Map<Long, SysOrg> byId) {
        SysOrg first = byId.get(id);
        if (first == null) {
            throw new BizException(ResultCode.FORBIDDEN, "所属机构不存在");
        }
        SysOrg current = first;
        Set<Long> visited = new HashSet<>();
        while (current != null) {
            if (!visited.add(current.getId()) || !Integer.valueOf(1).equals(current.getStatus())) {
                throw new BizException(ResultCode.FORBIDDEN, "所属机构或上级机构不可用");
            }
            if (current.getParentId() == null) {
                if ("province".equals(current.getType())) {
                    return first;
                }
                break;
            }
            current = byId.get(current.getParentId());
        }
        throw new BizException(ResultCode.FORBIDDEN, "机构归属不完整");
    }

    /**
     * 从 exam_user 重新生成完整机构树，并在同一事务中替换 sys_org。
     *
     * <p>目录清空前会校验现有后台账号和角色机构范围。任何仍被引用的旧机构
     * 都不会被静默删除。
     *
     * @return 同步统计
     */
    @Transactional(rollbackFor = Exception.class)
    public OrgSyncResultVO syncFromExaminees() {
        List<ExamineeOrgRow> sourceRows;
        try {
            sourceRows = normalizedRows();
        } catch (DataAccessException exception) {
            log.warn("同步学校信息读取 exam_user 失败：{}", exception.getMessage());
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE,
                    "用户数据正在导入或数据库繁忙，请完成导入后重试");
        }
        if (sourceRows.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "用户表中没有可同步的学校信息");
        }
        List<SysOrg> desired = buildOrganizations(sourceRows);
        Set<Long> desiredIds = desired.stream().map(SysOrg::getId)
                .collect(java.util.stream.Collectors.toSet());
        if (desiredIds.size() != desired.size()) {
            throw new BizException(ResultCode.BIZ_ERROR, "机构同步产生重复ID，请检查用户数据");
        }
        validateReferences(desiredIds);

        orgMapper.delete(new LambdaQueryWrapper<SysOrg>().isNotNull(SysOrg::getId));
        for (int from = 0; from < desired.size(); from += ORG_INSERT_BATCH_SIZE) {
            orgMapper.insertBatch(desired.subList(from,
                    Math.min(from + ORG_INSERT_BATCH_SIZE, desired.size())));
        }
        long cityCount = desired.stream().filter(org -> "city".equals(org.getType())).count();
        long countyCount = desired.stream().filter(org -> "county".equals(org.getType())).count();
        long schoolCount = desired.stream().filter(org -> "school".equals(org.getType())).count();
        return new OrgSyncResultVO(Math.toIntExact(cityCount), Math.toIntExact(countyCount),
                Math.toIntExact(schoolCount), desired.size());
    }

    private List<ExamineeOrgRow> normalizedRows() {
        Map<String, ExamineeOrgRow> bySchoolId = new LinkedHashMap<>();
        for (ExamineeOrgRow raw : scopedUserMapper.listOrganizationRows()) {
            String schoolId = trim(raw.getSchoolId());
            String city = trim(raw.getCity());
            String county = trim(raw.getCounty());
            String school = trim(raw.getSchoolName());
            if (schoolId.isEmpty()) {
                throw new BizException(ResultCode.BIZ_ERROR,
                        "存在未填写学校ID的答卷账号，请先补全 school_id 后再同步学校信息");
            }
            if (city.isEmpty() || county.isEmpty() || school.isEmpty()) {
                throw new BizException(ResultCode.BIZ_ERROR,
                        "学校ID " + schoolId + " 缺少市州、区县或学校名称");
            }
            ExamineeOrgRow row = new ExamineeOrgRow();
            row.setSchoolId(schoolId);
            row.setCity(city);
            row.setCounty(county);
            row.setSchoolName(school);
            ExamineeOrgRow existing = bySchoolId.putIfAbsent(schoolId, row);
            if (existing != null && !sameOrganization(existing, row)) {
                throw new BizException(ResultCode.BIZ_ERROR,
                        "学校ID " + schoolId + " 对应了多个学校或地区，请先清理名单数据");
            }
        }
        if (bySchoolId.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "用户表中没有有效的学校ID");
        }
        return new ArrayList<>(bySchoolId.values());
    }

    private boolean sameOrganization(ExamineeOrgRow left, ExamineeOrgRow right) {
        return left.getCity().equals(right.getCity())
                && left.getCounty().equals(right.getCounty())
                && left.getSchoolName().equals(right.getSchoolName());
    }

    private List<SysOrg> buildOrganizations(List<ExamineeOrgRow> rows) {
        Map<String, SysOrg> organizations = new LinkedHashMap<>();
        Map<String, Integer> citySorts = distinctSorts(rows, ExamineeOrgRow::getCity);
        Map<String, Integer> countySorts = distinctSorts(rows,
                row -> row.getCity() + "\u001f" + row.getCounty());
        Map<String, Integer> schoolSorts = distinctSorts(rows,
                row -> row.getCity() + "\u001f" + row.getCounty() + "\u001f" + row.getSchoolName());
        SysOrg province = organization(null, "province", PROVINCE_CODE, PROVINCE_NAME, 10);
        organizations.put(organizationKey(province), province);
        for (ExamineeOrgRow row : rows) {
            String cityCode = "city:" + row.getCity();
            SysOrg city = organizations.computeIfAbsent("city:" + cityCode,
                    key -> organization(province.getId(), "city", cityCode,
                            row.getCity(), citySorts.get(row.getCity())));
            String countyCode = "county:" + row.getCity() + "/" + row.getCounty();
            SysOrg county = organizations.computeIfAbsent("county:" + countyCode,
                    key -> organization(city.getId(), "county", countyCode, row.getCounty(),
                            countySorts.get(row.getCity() + "\u001f" + row.getCounty())));
            String schoolKey = row.getCity() + "\u001f" + row.getCounty() + "\u001f" + row.getSchoolName();
            String schoolCode = row.getSchoolId();
            organizations.computeIfAbsent("school:" + schoolCode,
                    key -> organization(county.getId(), "school", schoolCode,
                            row.getSchoolName(), schoolSorts.get(schoolKey)));
        }
        return organizations.values().stream()
                .sorted((left, right) -> {
                    int type = Integer.compare(typeOrder(left.getType()), typeOrder(right.getType()));
                    if (type != 0) {
                        return type;
                    }
                    int sort = Integer.compare(zeroIfNull(left.getSortNo()), zeroIfNull(right.getSortNo()));
                    return sort != 0 ? sort : Long.compareUnsigned(left.getId(), right.getId());
                }).toList();
    }

    private void validateReferences(Set<Long> desiredIds) {
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .select(SysUser::getId, SysUser::getOrgId)
                .isNotNull(SysUser::getOrgId));
        boolean missingUserOrg = users.stream()
                .anyMatch(user -> !desiredIds.contains(user.getOrgId()));
        if (missingUserOrg) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "有后台账号仍绑定即将删除的机构，请先调整账号机构后再同步");
        }
        List<SysRoleOrg> roleOrgs = roleOrgMapper.selectList(null);
        boolean missingRoleOrg = roleOrgs.stream().anyMatch(relation -> !desiredIds.contains(relation.getOrgId()));
        if (missingRoleOrg) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "有角色的数据范围仍引用即将删除的机构，请先调整角色范围后再同步");
        }
    }

    private Map<String, Integer> distinctSorts(List<ExamineeOrgRow> rows,
                                               java.util.function.Function<ExamineeOrgRow, String> keyMapper) {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (ExamineeOrgRow row : rows) {
            result.putIfAbsent(keyMapper.apply(row), result.size() * 10 + 10);
        }
        return result;
    }

    private SysOrg organization(Long parentId, String type, String code, String name, Integer sortNo) {
        SysOrg org = new SysOrg();
        org.setId(stableId(type + ":" + code));
        org.setParentId(parentId);
        org.setType(type);
        org.setCode(code);
        org.setName(name);
        org.setStatus(1);
        org.setSortNo(sortNo == null ? 0 : sortNo);
        return org;
    }

    private String organizationKey(SysOrg org) {
        return org.getType() + ":" + org.getCode();
    }

    private long stableId(String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(("survey-org:" + code).getBytes(StandardCharsets.UTF_8));
            long value = ByteBuffer.wrap(digest, 0, Long.BYTES).getLong() & Long.MAX_VALUE;
            return value == 0L ? 1L : value;
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("JVM 不支持 SHA-256", exception);
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private int typeOrder(String type) {
        return switch (type) {
            case "province" -> 0;
            case "city" -> 1;
            case "county" -> 2;
            case "school" -> 3;
            default -> 4;
        };
    }

    private int zeroIfNull(Integer value) {
        return value == null ? 0 : value;
    }

    /** 机构目录同步提交后换代；其他实例下一次读取即可发现，不使用定时任务。 */
    private void invalidateCache() {
        try {
            redis.opsForValue().increment(CACHE_VERSION_KEY);
            cachedSnapshot = null;
        } catch (Exception e) {
            // 同步已提交，版本更新失败最多让其他实例继续使用旧快照；下一次同步会再次换代
            log.warn("机构目录缓存版本更新失败，其他实例可能暂时使用旧快照", e);
        }
    }

    private String readVersion() {
        try {
            String version = redis.opsForValue().get(CACHE_VERSION_KEY);
            if (version != null) {
                return version;
            }
            Boolean created = redis.opsForValue().setIfAbsent(CACHE_VERSION_KEY, "0");
            String current = Boolean.TRUE.equals(created) ? "0" : redis.opsForValue().get(CACHE_VERSION_KEY);
            return current == null ? "0" : current;
        } catch (Exception e) {
            // Redis 不可用时继续使用本实例快照；没有快照则查库，登录仍可工作
            OrgSnapshot current = cachedSnapshot;
            return current == null ? "redis-unavailable" : current.version();
        }
    }

    public record OrgSnapshot(String version, List<SysOrg> organizations, Map<Long, SysOrg> byId,
                              Map<String, Integer> schoolIdentityCounts) {
    }
}
