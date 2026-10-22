package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.service.ExamUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 名单分页的实现。三个设计点，改之前先看懂：
 *
 * <ol>
 *   <li><b>角色中文名不 JOIN，用 Map 组装</b>：exam_role 是 7 行的字典表，
 *       全量载入建 Map，一页 20 行逐个查。比手写 XML JOIN 简单，
 *       字典表行数可控（角色是几十个，不是几十万）。</li>
 *   <li><b>筛选动态拼</b>：LambdaQueryWrapper 条件重载的第一个参数是 boolean，
 *       false 时 MP 直接不拼这个条件 —— "没传就不限"靠它实现。</li>
 *   <li><b>role 可能查不到</b>：分库后没有物理外键，role_id 指向的角色可能被删
 *       （或导入时写错）。这时 roleCode/roleName 置 null，前端降级显示 id，
 *       ⛔ 不抛异常让整页列表挂掉。</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class ExamUserServiceImpl implements ExamUserService {

    private final ExamUserMapper examUserMapper;
    private final ExamRoleMapper examRoleMapper;

    @Override
    public ExamUserPageVO page(ExamUserPageDTO dto) {
        // 1. 角色字典全量载入：id → 角色（7 行，免 JOIN）
        Map<Integer, ExamRole> roleMap = examRoleMapper.selectList(null).stream()
                .collect(Collectors.toMap(ExamRole::getId, Function.identity()));

        // 2. 拼条件：传了才拼（boolean 重载）
        //    keyword 要 OR 两个字段，必须包在 and() 里 —— 不包的话 SQL 优先级会乱
        LambdaQueryWrapper<ExamUser> qw = new LambdaQueryWrapper<>();
        qw.eq(StringUtils.hasText(dto.getCity()), ExamUser::getCity, dto.getCity())
                .eq(StringUtils.hasText(dto.getCounty()), ExamUser::getCounty, dto.getCounty())
                .eq(dto.getRoleId() != null, ExamUser::getRoleId, dto.getRoleId())
                .and(StringUtils.hasText(dto.getKeyword()), w -> w
                        .like(ExamUser::getUsername, dto.getKeyword())
                        .or()
                        .like(ExamUser::getRealName, dto.getKeyword()))
                .orderByDesc(ExamUser::getId);

        // 3. 分页：一句同时做"查当前页" + "算总数"（分页插件第 0 步注册）
        Page<ExamUser> p = examUserMapper.selectPage(
                new Page<>(dto.getPage(), dto.getSize()), qw);

        // 4. 组装 VO：实体 → Item（⛔ password 不进 VO；role 查不到就 null）
        List<ExamUserPageVO.Item> items = p.getRecords().stream()
                .map(u -> {
                    ExamRole role = roleMap.get(u.getRoleId());
                    return new ExamUserPageVO.Item(
                            u.getId(),
                            u.getUsername(),
                            u.getRealName(),
                            u.getSchoolName(),
                            u.getCity(),
                            u.getCounty(),
                            u.getGrade(),
                            u.getRoleId(),
                            role == null ? null : role.getCode(),
                            role == null ? null : role.getName(),
                            u.getStatus(),
                            u.getCreateTime());
                })
                .toList();

        ExamUserPageVO vo = new ExamUserPageVO();
        vo.setTotal(p.getTotal());
        vo.setList(items);
        return vo;
    }
}
