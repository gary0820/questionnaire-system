package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.service.AdminAnswerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 姓名和地区先通过 auth 筛出用户 ID，再对答卷做数据库分页；分页后批量补用户摘要。
 */
@Service
@RequiredArgsConstructor
public class AdminAnswerServiceImpl implements AdminAnswerService {

    private final AnswerMapper answerMapper;
    private final AuthUserClient authUserClient;

    @Override
    public AnswerPageVO page(AnswerPageRequestDTO query) {
        // 网关允许答卷者进入 /api/exam/**，管理端查询必须在访问数据库前再校验角色。
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可查询答题记录");
        }

        // answer 表只有 userId，姓名/地区存在 auth 库。按这两条筛选时先经 auth 算出
        // 命中的用户 ID 集合，再回头分页 answer —— 不在本服务里 JOIN 别人的表（微服务硬约束）。
        List<Long> matchedUserIds = null;
        if (StringUtils.hasText(query.getRealName()) || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty())) {
            ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
            userQuery.setRealName(StringUtils.hasText(query.getRealName()) ? query.getRealName().trim() : null);
            userQuery.setCity(StringUtils.hasText(query.getCity()) ? query.getCity().trim() : null);
            userQuery.setCounty(StringUtils.hasText(query.getCounty()) ? query.getCounty().trim() : null);
            matchedUserIds = authUserClient.listIdsByCondition(userQuery).orThrow();
            // 命中 0 人 = 任何答卷都不可能匹配，直接短路返回，
            // 跳过 answer 查询和后面的批量补摘要
            if (matchedUserIds == null || matchedUserIds.isEmpty()) {
                return new AnswerPageVO(0, List.of());
            }
        }

        LambdaQueryWrapper<Answer> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(Answer::getId, Answer::getUserId, Answer::getQuestionnaireId, Answer::getCreateTime)
                .eq(query.getUserId() != null, Answer::getUserId, query.getUserId())
                .eq(query.getQuestionnaireId() != null, Answer::getQuestionnaireId, query.getQuestionnaireId())
                .in(matchedUserIds != null, Answer::getUserId, matchedUserIds)
                // create_time 相同（同秒提交）时 id 倒序兜底，保证翻页顺序确定
                .orderByDesc(Answer::getCreateTime, Answer::getId);

        Page<Answer> page = answerMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        List<Answer> records = page.getRecords();
        if (records.isEmpty()) {
            return new AnswerPageVO(page.getTotal(), List.of());
        }

        // 分页后再批量取用户摘要：一次 RPC 拿全页的人，而不是每行一次（N+1）。
        // 用户可能在 auth 侧被删除，取不到就保留该行、字段留空，属于正常数据而非异常。
        List<Long> userIds = records.stream().map(Answer::getUserId).distinct().toList();
        List<UserBriefVO> userBriefs = authUserClient.listByIds(userIds).orThrow();
        Map<Long, UserBriefVO> userById = userBriefs == null ? Map.of() : userBriefs.stream()
                .collect(Collectors.toMap(UserBriefVO::getId, Function.identity(), (left, right) -> left));

        List<AnswerPageVO.Item> rows = records.stream().map(answer -> {
            AnswerPageVO.Item item = new AnswerPageVO.Item(
                    answer.getId(), answer.getUserId(), answer.getQuestionnaireId(), answer.getCreateTime());
            UserBriefVO brief = userById.get(answer.getUserId());
            if (brief != null) {
                item.setAccount(brief.getUsername());
                item.setName(brief.getRealName());
                item.setSchoolName(brief.getSchoolName());
                // 市/县各自可能为空，逐段兜底拼出展示名
                boolean hasCity = StringUtils.hasText(brief.getCity());
                boolean hasCounty = StringUtils.hasText(brief.getCounty());
                item.setRegionName(hasCity && hasCounty ? brief.getCity() + " / " + brief.getCounty()
                        : hasCity ? brief.getCity()
                        : hasCounty ? brief.getCounty() : null);
            }
            return item;
        }).toList();
        return new AnswerPageVO(page.getTotal(), rows);
    }
}
