package com.guizhou.survey.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.entity.ExamUser;
import com.guizhou.survey.mapper.ExamUserMapper;
import com.guizhou.survey.service.ExamUserService;
import com.guizhou.survey.vo.ExamUserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.stream.Collectors;

/**
 * 答卷者名单查询。
 *
 * <p>2026-10-19 两次变更：
 * <ol>
 *   <li>取消「账号按辖区限权」—— 原先会调 DataScopeHelper 把会话里的 scope 拼成
 *       {@code AND city = '贵阳市'} 追加到 SQL 上，现在没有区县账号了，那段条件不需要。</li>
 *   <li>表名 roster → exam_user。</li>
 * </ol>
 *
 * <p>2026-10-20：exam_user 删掉 audience 换成 role_id，
 * 按身份筛选的参数相应从 audience 改成 roleId（值仍是「小学教师」这种角色的 id）。
 *
 * <p>⚠️ {@code city} / {@code county} 两个参数保留，语义是纯筛选：
 * 报表页按市/区县过滤就靠它。真正的安全边界是「有没有登录」，由拦截器负责，不是这里。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamUserServiceImpl implements ExamUserService {

    private final ExamUserMapper examUserMapper;

    @Override
    public Page<ExamUserVO> page(long pageNo, long size, String city, String county, Integer roleId) {
        long safePage = Math.max(pageNo, 1);
        long safeSize = Math.min(Math.max(size, 1), 100);

        LambdaQueryWrapper<ExamUser> wrapper = new LambdaQueryWrapper<>();

        // 传了才加条件，没传就是全量（eq 的第一个参数是「要不要拼这段条件」的开关）
        wrapper.eq(StringUtils.hasText(city), ExamUser::getCity, city);
        wrapper.eq(StringUtils.hasText(county), ExamUser::getCounty, county);
        wrapper.eq(roleId != null, ExamUser::getRoleId, roleId);

        // 排序字段写死，不给前端传 sortBy 的机会（拼进 SQL 就是注入面）
        wrapper.orderByAsc(ExamUser::getId);

        Page<ExamUser> page = examUserMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        log.debug("[答卷者查询] page={} size={} city={} county={} roleId={} 命中={} 条",
                safePage, safeSize, city, county, roleId, page.getTotal());

        // 实体 → VO：名单表含密码列，整行序列化出去不行（Page.convert 只返回 IPage，这里手工组装保持出参类型为 Page）
        Page<ExamUserVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        voPage.setRecords(page.getRecords().stream()
                .map(user -> ExamUserVO.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .realName(user.getRealName())
                        .schoolName(user.getSchoolName())
                        .city(user.getCity())
                        .county(user.getCounty())
                        .grade(user.getGrade())
                        .roleId(user.getRoleId())
                        .status(user.getStatus())
                        .createTime(user.getCreateTime())
                        .updateTime(user.getUpdateTime())
                        .build())
                .collect(Collectors.toList()));
        return voPage;
    }
}
