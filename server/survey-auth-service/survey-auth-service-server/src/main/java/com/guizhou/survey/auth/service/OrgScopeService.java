package com.guizhou.survey.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.dto.SysOrgRequestDTO;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.SysOrgVO;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysOrgMapper;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.*;
import com.guizhou.survey.common.util.UuidUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import java.util.*;

/** 机构、有效祖先和学校归属统一解析，没有可信归属就拒绝。@author survey @since 2026-11-10 */
@Service
@RequiredArgsConstructor
public class OrgScopeService {
    private final SysOrgMapper orgMapper;
    private final SysUserMapper userMapper;

    /** 核验机构及完整祖先链，阻止停用祖先或异常环扩大范围。 */
    public SysOrg requireActive(Long id) {
        if (id == null) { throw new BizException(ResultCode.FORBIDDEN, "账号尚未绑定有效机构"); }
        SysOrg first = orgMapper.selectById(id);
        SysOrg node = first;
        Set<Long> visited = new HashSet<>();
        while (node != null) {
            if (!visited.add(node.getId()) || !Integer.valueOf(1).equals(node.getStatus())) {
                throw new BizException(ResultCode.FORBIDDEN, "所属机构或上级机构不可用");
            }
            if (node.getParentId() == null) {
                if (!"province".equals(node.getType())) { break; }
                return first;
            }
            node = orgMapper.selectById(node.getParentId());
        }
        throw new BizException(ResultCode.FORBIDDEN, "机构归属不完整");
    }

    /** 原用户必须仍存在且角色、机构与可信会话一致。 */
    public void requireCurrent() {
        LoginUser actor = UserContext.require();
        SysUser current = userMapper.selectById(actor.getUserId());
        if (current == null || !Integer.valueOf(1).equals(current.getStatus())
                || !Objects.equals(current.getRole(), actor.getRole())
                || !Objects.equals(current.getOrgId(), actor.getOrgId())) {
            throw new BizException(ResultCode.FORBIDDEN, "账号归属或权限已改变，请重新登录");
        }
        if (Roles.VIEWER.equals(actor.getRole())) { requireActive(current.getOrgId()); }
    }

    /** 只返回授权子树，不返回上级及其他辖区。 */
    public List<SysOrgVO> tree() {
        requireCurrent();
        LoginUser actor = UserContext.require();
        List<SysOrg> all = orgMapper.selectList(new LambdaQueryWrapper<SysOrg>()
                .orderByAsc(SysOrg::getSortNo).orderByAsc(SysOrg::getId));
        Map<Long, SysOrg> byId = new HashMap<>();
        all.forEach(org -> byId.put(org.getId(), org));
        return all.stream().filter(org -> Roles.ADMIN.equals(actor.getRole())
                        || descendsFrom(org, actor.getOrgId(), byId))
                .map(org -> new SysOrgVO(org.getId(), org.getParentId(), org.getType(),
                        org.getCode(), org.getName(), org.getStatus())).toList();
    }

    /** 第一版基础维护仅新增，不开放高风险转隶与改名。 */
    public Long create(SysOrgRequestDTO dto) {
        AdminPermissions.require(AdminPermissions.ORG_MANAGE);
        if ("province".equals(dto.getType())) {
            if (dto.getParentId() != null || orgMapper.selectCount(new LambdaQueryWrapper<SysOrg>()
                    .eq(SysOrg::getType, "province")) > 0) {
                throw new BizException(ResultCode.BIZ_ERROR, "仅允许一个省级根机构，且不设上级");
            }
        } else {
            SysOrg parent = requireActive(dto.getParentId());
            boolean valid = switch (dto.getType()) {
                case "city" -> "province".equals(parent.getType());
                case "county" -> "city".equals(parent.getType());
                case "school" -> !"school".equals(parent.getType());
                default -> false;
            };
            if (!valid) { throw new BizException(ResultCode.BIZ_ERROR, "上级机构类型不匹配"); }
        }
        SysOrg org = new SysOrg();
        org.setId(UuidUtils.nextId());
        org.setParentId(dto.getParentId());
        org.setType(dto.getType());
        org.setCode(dto.getCode().trim());
        org.setName(dto.getName().trim());
        org.setStatus(1);
        org.setSortNo(0);
        try { orgMapper.insert(org); }
        catch (DuplicateKeyException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "该类型的机构编码已经存在");
        }
        return org.getId();
    }

    /** 同地区同校名存在多个机构时整次请求拒绝，不猜测学校身份。 */
    public List<SchoolScopeVO> schools() {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        requireCurrent();
        LoginUser actor = UserContext.require();
        List<SysOrg> all = orgMapper.selectList(null);
        Map<Long, SysOrg> byId = new HashMap<>();
        all.forEach(org -> byId.put(org.getId(), org));
        List<SchoolScopeVO> selected = new ArrayList<>();
        Map<List<String>, Integer> identities = new HashMap<>();
        for (SysOrg school : all) {
            if (!"school".equals(school.getType())) { continue; }
            String city = null;
            String county = null;
            SysOrg parent = school;
            Set<Long> seen = new HashSet<>();
            boolean active = true;
            while (parent != null && seen.add(parent.getId())) {
                active &= Integer.valueOf(1).equals(parent.getStatus());
                if ("city".equals(parent.getType())) { city = parent.getName(); }
                if ("county".equals(parent.getType())) { county = parent.getName(); }
                if (parent.getParentId() == null) {
                    active &= "province".equals(parent.getType());
                    break;
                }
                parent = byId.get(parent.getParentId());
            }
            active &= parent != null && parent.getParentId() == null;
            identities.merge(Arrays.asList(city, county, school.getName()), 1, Integer::sum);
            if (Roles.ADMIN.equals(actor.getRole()) || descendsFrom(school, actor.getOrgId(), byId)) {
                if (!active) { throw new BizException(ResultCode.FORBIDDEN, "授权学校归属异常或机构已停用"); }
                selected.add(new SchoolScopeVO(school.getId(), city, county, school.getName(), null));
            }
        }
        for (SchoolScopeVO school : selected) {
            if (identities.get(Arrays.asList(school.getCity(), school.getCounty(), school.getSchool())) > 1) {
                throw new BizException(ResultCode.FORBIDDEN, "存在同地区同名学校，需确认学校编码映射后才能查询");
            }
        }
        return selected;
    }

    /** 父链判断在树展示、学校过滤共用。 */
    private boolean descendsFrom(SysOrg org, Long ancestor, Map<Long, SysOrg> byId) {
        Set<Long> visited = new HashSet<>();
        SysOrg node = org;
        while (node != null && visited.add(node.getId())) {
            if (node.getId().equals(ancestor)) { return true; }
            node = byId.get(node.getParentId());
        }
        return false;
    }
}
