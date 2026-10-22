package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.service.ExamUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    /** 新增时的默认初始密码。明文入库，首次登录成功后由登录逻辑升级为 BCrypt */
    private static final String DEFAULT_PASSWORD = "123456";

    /** 批量回显档案时单次 IN 的上限。几万 id 一次拼进去 SQL 文本过长、执行计划膨胀 */
    private static final int BRIEF_BATCH_SIZE = 1000;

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
    @Override
    public Long create(ExamUserSaveDTO dto) {
        // 1. 账号查重：exam_user 上没有唯一索引（8 张表只留主键），只能应用层挡
        Long same = examUserMapper.selectCount(new LambdaQueryWrapper<ExamUser>()
                .eq(ExamUser::getUsername, dto.getUsername()));
        if (same != null && same > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号已存在：" + dto.getUsername());
        }

        // 2. 角色必须存在：role_id 没有物理外键，写错也能插，但登录时会"该账号没有角色"
        if (examRoleMapper.selectById(dto.getRoleId()) == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "所选角色不存在，请刷新页面重试");
        }

        // 3. 落库。密码存明文（懒加密会处理），status 固定 1
        ExamUser user = new ExamUser();
        user.setUsername(dto.getUsername().trim());
        user.setPassword(StringUtils.hasText(dto.getPassword()) ? dto.getPassword() : DEFAULT_PASSWORD);
        user.setRealName(dto.getRealName());
        user.setSchoolName(dto.getSchoolName());
        user.setCity(dto.getCity());
        user.setCounty(dto.getCounty());
        user.setGrade(dto.getGrade());
        user.setRoleId(dto.getRoleId());
        user.setStatus(1);
        examUserMapper.insert(user);   // MP 会把自增 id 回填到 user.id
        return user.getId();
    }

    @Override
    public List<UserBriefVO> listBriefByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }

        // 去重去空：一份问卷里同一个人可能交过多次（每次提交一行），
        // 直接 IN 会让列表白白膨胀几倍
        List<Long> distinctIds = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return List.of();
        }

        List<UserBriefVO> result = new ArrayList<>(distinctIds.size());
        // 分批查：单批 1000 条时 SQL 文本只有几十 KB，MySQL 解析和主键定位都还很快；
        // 一次塞几万个会顶到 max_allowed_packet 边缘，且执行计划退化
        for (int from = 0; from < distinctIds.size(); from += BRIEF_BATCH_SIZE) {
            List<Long> batch = distinctIds.subList(
                    from, Math.min(from + BRIEF_BATCH_SIZE, distinctIds.size()));

            // 只 select 用到的 6 列 —— password 连查都不查，比"查了不放进 VO"更彻底
            examUserMapper.selectList(new LambdaQueryWrapper<ExamUser>()
                            .select(ExamUser::getId, ExamUser::getUsername, ExamUser::getRealName,
                                    ExamUser::getSchoolName, ExamUser::getCity, ExamUser::getCounty)
                            .in(ExamUser::getId, batch)
                            .orderByAsc(ExamUser::getId))
                    .forEach(u -> result.add(new UserBriefVO(
                            u.getId(), u.getUsername(), u.getRealName(),
                            u.getSchoolName(), u.getCity(), u.getCounty())));
        }

        // 入参顺序不可控、又是分批查的，排一次让返回结果可复现
        result.sort(Comparator.comparing(UserBriefVO::getId));
        return result;
    }
}
