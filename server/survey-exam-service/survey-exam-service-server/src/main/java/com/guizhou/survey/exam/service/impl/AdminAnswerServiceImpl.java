package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport.UnsubmittedAssignment;
import com.guizhou.survey.exam.util.MojibakeRepair;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 姓名和地区先通过 auth 筛出用户 ID，再对答卷做数据库分页；分页后批量补用户摘要。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AdminAnswerServiceImpl implements AdminAnswerService {

    private static final String ANSWER_TOTAL_CACHE_KEY = "survey:exam:answer:total";
    private static final Duration ANSWER_TOTAL_CACHE_TTL = Duration.ofMinutes(10);
    private static final long ANSWER_TOTAL_INITIAL_DELAY_MILLIS = 5_000L;
    private static final long ANSWER_TOTAL_REFRESH_DELAY_MILLIS = 300_000L;

    private final AnswerMapper answerMapper;
    private final AdminAnswerQuerySupport querySupport;
    private final QuestionClient questionClient;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redis;

    @Override
    public AnswerPageVO page(AnswerPageRequestDTO query) {
        // 网关允许答卷者进入 /api/exam/**，管理端查询必须在访问数据库前再校验角色。
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可查询答题记录");
        }

        List<Long> matchedUserIds = querySupport.matchedSubmittedUserIds(query);
        if (matchedUserIds != null && matchedUserIds.isEmpty()) {
            return new AnswerPageVO(0, List.of());
        }

        LambdaQueryWrapper<Answer> wrapper = new LambdaQueryWrapper<Answer>()
                .eq(query.getUserId() != null, Answer::getUserId, query.getUserId())
                .eq(query.getQuestionnaireId() != null, Answer::getQuestionnaireId, query.getQuestionnaireId())
                .in(matchedUserIds != null, Answer::getUserId, matchedUserIds);

        boolean allAnswers = query.getUserId() == null
                && query.getQuestionnaireId() == null
                && matchedUserIds == null;
        long total;
        if (allAnswers) {
            String cached = null;
            try {
                cached = redis.opsForValue().get(ANSWER_TOTAL_CACHE_KEY);
            } catch (RuntimeException e) {
                log.warn("[答卷总数] 读取缓存失败，降级查库", e);
            }
            total = cached == null ? countAllAnswers() : Long.parseLong(cached);
        } else {
            total = answerMapper.selectCount(wrapper);
        }
        if (total == 0) {
            return new AnswerPageVO(0, List.of());
        }

        long offset = (long) (query.getPage() - 1) * query.getSize();
        if (offset >= total) {
            return new AnswerPageVO(total, List.of());
        }
        int limit = (int) Math.min(query.getSize(), total - offset);
        boolean reverse = offset > total / 2;
        long pageOffset = reverse ? total - offset - limit : offset;
        wrapper.select(Answer::getId, Answer::getUserId, Answer::getQuestionnaireId, Answer::getCreateTime);
        if (reverse) {
            wrapper.orderByAsc(Answer::getCreateTime, Answer::getId);
        } else {
            wrapper.orderByDesc(Answer::getCreateTime, Answer::getId);
        }
        List<Answer> records = new ArrayList<>(answerMapper.selectList(
                wrapper.last("LIMIT " + limit + " OFFSET " + pageOffset)));
        if (reverse) {
            Collections.reverse(records);
        }
        if (records.isEmpty()) {
            return new AnswerPageVO(total, List.of());
        }

        // 分页后再批量取用户摘要：一次 RPC 拿全页的人，而不是每行一次（N+1）。
        // 用户可能在 auth 侧被删除，取不到就保留该行、字段留空，属于正常数据而非异常。
        List<Long> userIds = records.stream().map(Answer::getUserId).distinct().toList();
        Map<Long, UserBriefVO> userById = querySupport.usersByIds(userIds);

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
        return new AnswerPageVO(total, rows);
    }

    /** 启动后预热、此后每 5 分钟刷新，用户请求无需承担全表精确计数。 */
    @Scheduled(initialDelay = ANSWER_TOTAL_INITIAL_DELAY_MILLIS,
            fixedDelay = ANSWER_TOTAL_REFRESH_DELAY_MILLIS)
    public void refreshAnswerTotalCache() {
        try {
            countAllAnswers();
        } catch (RuntimeException e) {
            log.warn("[答卷总数] 后台刷新失败，等待下次重试", e);
        }
    }

    @Override
    public UnsubmittedPageVO pageUnsubmitted(UnsubmittedPageRequestDTO query) {
        // 网关允许答卷者进入 /api/exam/**，管理端查询必须在访问数据库前再校验角色。
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可查询未答卷人员");
        }

        AdminAnswerQuerySupport.UnsubmittedPageResult pageResult =
                querySupport.unsubmittedPage(query);
        long total = pageResult.total();
        if (total == 0) {
            return new UnsubmittedPageVO(0, List.of());
        }
        List<UnsubmittedAssignment> pageAssignments = pageResult.assignments();
        if (pageAssignments.isEmpty()) {
            return new UnsubmittedPageVO(total, List.of());
        }

        List<Long> pageUserIds = pageAssignments.stream().map(UnsubmittedAssignment::userId).distinct().toList();
        Map<Long, UserBriefVO> userById = querySupport.usersByIds(pageUserIds);
        List<Integer> pageQuestionnaireIds = pageAssignments.stream()
                .map(UnsubmittedAssignment::questionnaireId).distinct().toList();
        Map<Integer, String> questionnaireNames = querySupport.questionnaireNames(pageQuestionnaireIds);

        List<UnsubmittedPageVO.Item> rows = pageAssignments.stream().map(assignment -> {
            UnsubmittedPageVO.Item item = new UnsubmittedPageVO.Item();
            item.setUserId(assignment.userId());
            item.setQuestionnaireId(assignment.questionnaireId());
            item.setQuestionnaireName(questionnaireNames.getOrDefault(
                    assignment.questionnaireId(), "问卷 #" + assignment.questionnaireId()));
            UserBriefVO brief = userById.get(assignment.userId());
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

        UserBriefVO userBrief = querySupport.usersByIds(List.of(answer.getUserId())).get(answer.getUserId());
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

    private long countAllAnswers() {
        long total = answerMapper.selectCount(new LambdaQueryWrapper<>());
        try {
            redis.opsForValue().set(ANSWER_TOTAL_CACHE_KEY, String.valueOf(total), ANSWER_TOTAL_CACHE_TTL);
        } catch (RuntimeException e) {
            log.warn("[答卷总数] 写入缓存失败，不影响本次查询", e);
        }
        return total;
    }
}
