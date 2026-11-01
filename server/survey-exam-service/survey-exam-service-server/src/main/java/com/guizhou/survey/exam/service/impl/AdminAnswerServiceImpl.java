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
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedPageVO;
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
import java.util.stream.Stream;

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
        // auth 侧对空白条件按「不限」处理，所以这里只需去掉首尾空格，不用 blank 转 null。
        List<Long> matchedUserIds = null;
        if (StringUtils.hasText(query.getRealName()) || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty())) {
            ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
            userQuery.setRealName(StringUtils.trimWhitespace(query.getRealName()));
            userQuery.setCity(StringUtils.trimWhitespace(query.getCity()));
            userQuery.setCounty(StringUtils.trimWhitespace(query.getCounty()));
            matchedUserIds = authUserClient.listIdsByCondition(userQuery).orThrow();
            // 命中 0 人 = 任何答卷都不可能匹配，直接短路返回
            if (matchedUserIds.isEmpty()) {
                return new AnswerPageVO(0, List.of());
            }
        }

        LambdaQueryWrapper<Answer> wrapper = new LambdaQueryWrapper<>();
        // 只取列表需要的四列，不整行取出 answers 大字段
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
        Map<Long, UserBriefVO> userById = userBriefs.stream()
                .collect(Collectors.toMap(UserBriefVO::getId, Function.identity()));

        List<AnswerPageVO.Item> rows = records.stream().map(answer -> {
            AnswerPageVO.Item item = new AnswerPageVO.Item(
                    answer.getId(), answer.getUserId(), answer.getQuestionnaireId(), answer.getCreateTime());
            UserBriefVO brief = userById.get(answer.getUserId());
            if (brief != null) {
                item.setAccount(brief.getUsername());
                item.setName(brief.getRealName());
                item.setSchoolName(brief.getSchoolName());
                // 市/县各自可能为空，逐段兜底拼出展示名
                String regionName = Stream.of(brief.getCity(), brief.getCounty())
                        .filter(StringUtils::hasText)
                        .collect(Collectors.joining(" / "));
                item.setRegionName(StringUtils.hasText(regionName) ? regionName : null);
            }
            return item;
        }).toList();
        return new AnswerPageVO(page.getTotal(), rows);
    }

    @Override
    public UnsubmittedPageVO pageUnsubmitted(UnsubmittedPageRequestDTO query) {
        // 网关允许答卷者进入 /api/exam/**，管理端查询必须在访问数据库前再校验角色。
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可查询未答卷人员");
        }

        // TODO 待 auth 接口到位后实现，步骤如下：
        //
        // 1. 取应答名单：调 authUserClient.listIdsByCondition，入参带上
        //    questionnaireId / city / county / realName（去首尾空格）。
        //    依赖 auth 扩展 ExamUserIdQueryDTO.questionnaireId：传了它时只返回 status = 1、
        //    且角色经 exam_role_questionnaire 映射到这套卷的人。
        //    命中超过 5000 人 auth 会报错，原样抛给前端（提示补充区县或姓名），不要降级成空结果。
        //    命中 0 人直接返回 new UnsubmittedPageVO(0, List.of())。
        //
        // 2. 取已交名单：在本服务 answer 表里查 questionnaire_id = ? 且 user_id IN (应答名单) 的
        //    去重 user_id，只 select user_id 一列，不取 answers 大字段。
        //    单表查询，用 LambdaQueryWrapper 即可，不需要写 XML。
        //
        // 3. 求差集：应答名单 − 已交名单 = 未答卷人员 id。
        //    按 id 升序排列，保证翻页顺序稳定；total = 差集大小。
        //
        // 4. 内存分页：按 page / size 从差集中截取当前页的 id。
        //    差集上限 5000 人（受第 1 步限制），内存分页可以接受；截取结果为空时返回空 rows。
        //
        // 5. 补摘要：只对当前页的 id 调 authUserClient.listByIds，拼成 UnsubmittedPageVO.Item：
        //    account = username，name = realName，schoolName 原样，
        //    regionName = 市 / 区县（各自为空时跳过，与 page() 里的拼法一致），
        //    roleName 依赖 auth 给 UserBriefVO 补 roleName 字段；auth 不补的话这一列留空。
        //    auth 侧查不到的 id（已被删除）保留该行、字段留空。
        //
        // 6. 返回 new UnsubmittedPageVO(差集大小, 当前页 rows)。
        return new UnsubmittedPageVO(0, List.of());
    }
}
