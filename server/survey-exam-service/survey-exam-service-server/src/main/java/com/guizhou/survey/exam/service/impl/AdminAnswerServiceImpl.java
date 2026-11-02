package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.guizhou.survey.exam.api.vo.AnswerDetailVO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedPageVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.service.AdminAnswerService;
import com.guizhou.survey.exam.service.MojibakeRepair;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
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
    private final QuestionClient questionClient;
    private final ObjectMapper objectMapper;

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

        // 1. 取应答名单：auth 按问卷+地区筛，只返回 status=1 且角色映射到该卷的人
        ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
        userQuery.setQuestionnaireId(query.getQuestionnaireId());
        userQuery.setCity(StringUtils.trimWhitespace(query.getCity()));
        userQuery.setCounty(StringUtils.trimWhitespace(query.getCounty()));
        userQuery.setRealName(StringUtils.trimWhitespace(query.getRealName()));
        List<Long> shouldAnswerIds = authUserClient.listIdsByCondition(userQuery).orThrow();
        if (shouldAnswerIds.isEmpty()) {
            return new UnsubmittedPageVO(0, List.of());
        }

        // 2. 取已交名单：该卷里已交过的人（去重）
        List<Long> submittedIds = answerMapper.selectList(new LambdaQueryWrapper<Answer>()
                        .select(Answer::getUserId)
                        .eq(Answer::getQuestionnaireId, query.getQuestionnaireId())
                        .in(Answer::getUserId, shouldAnswerIds))
                .stream().map(Answer::getUserId).distinct().toList();

        // 3. 求差集：未答卷 = 应答 - 已交，按 id 升序保证翻页稳定
        List<Long> unsubmittedIds = shouldAnswerIds.stream()
                .filter(id -> !submittedIds.contains(id))
                .sorted()
                .toList();
        long total = unsubmittedIds.size();
        if (total == 0) {
            return new UnsubmittedPageVO(0, List.of());
        }

        // 4. 内存分页：差集上限 5000（auth 限制），可内存分页
        int start = (query.getPage() - 1) * query.getSize();
        if (start >= total) {
            return new UnsubmittedPageVO(total, List.of());
        }
        List<Long> pageIds = unsubmittedIds.stream()
                .skip(start)
                .limit(query.getSize())
                .toList();

        // 5. 补摘要：只取当前页的人
        List<UserBriefVO> userBriefs = authUserClient.listByIds(pageIds).orThrow();
        Map<Long, UserBriefVO> userById = userBriefs.stream()
                .collect(Collectors.toMap(UserBriefVO::getId, Function.identity()));

        List<UnsubmittedPageVO.Item> rows = pageIds.stream().map(userId -> {
            UnsubmittedPageVO.Item item = new UnsubmittedPageVO.Item();
            item.setUserId(userId);
            UserBriefVO brief = userById.get(userId);
            if (brief != null) {
                item.setAccount(brief.getUsername());
                item.setName(brief.getRealName());
                item.setSchoolName(brief.getSchoolName());
                String regionName = Stream.of(brief.getCity(), brief.getCounty())
                        .filter(StringUtils::hasText)
                        .collect(Collectors.joining(" / "));
                item.setRegionName(StringUtils.hasText(regionName) ? regionName : null);
            }
            return item;
        }).toList();

        return new UnsubmittedPageVO(total, rows);
    }

    @Override
    public AnswerDetailVO getDetail(Long answerId) {
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可查看答卷详情");
        }

        Answer answer = answerMapper.selectById(answerId);
        if (answer == null) {
            throw new BizException(ResultCode.NOT_FOUND, "答卷不存在");
        }

        UserBriefVO userBrief = authUserClient.listByIds(List.of(answer.getUserId())).orThrow()
                .stream().findFirst().orElse(null);
        QuestionnairePaperDTO paper = questionClient.paper(answer.getQuestionnaireId()).orThrow();

        List<AnswerDetailVO.AnswerItem> answerItems = List.of();
        if (StringUtils.hasText(answer.getAnswers())) {
            try {
                answerItems = objectMapper.readValue(answer.getAnswers(),
                        new TypeReference<List<AnswerDetailVO.AnswerItem>>() {});
                answerItems = answerItems.stream()
                        .map(item -> new AnswerDetailVO.AnswerItem(
                                item.getQuestionId(), MojibakeRepair.repairValue(item.getValue())))
                        .toList();
            } catch (Exception e) {
                throw new BizException(ResultCode.SERVER_ERROR, "答案解析失败");
            }
        }

        AnswerDetailVO detail = new AnswerDetailVO();
        detail.setAnswerId(answer.getId());
        detail.setUserId(answer.getUserId());
        detail.setQuestionnaireId(answer.getQuestionnaireId());
        detail.setCreateTime(answer.getCreateTime());
        detail.setPaper(paper);
        detail.setAnswers(answerItems);
        if (userBrief != null) {
            detail.setUsername(userBrief.getUsername());
            detail.setRealName(userBrief.getRealName());
        }
        if (paper != null) {
            detail.setQuestionnaireName(paper.getName());
        }
        return detail;
    }
}
