package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerDetailVO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedCountVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedPageVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.service.AdminAnswerService;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport.UnsubmittedAssignment;
import com.guizhou.survey.exam.support.ProfileAnswerCountService;
import com.guizhou.survey.exam.support.LatestAnswerCountService;
import com.guizhou.survey.exam.support.QueryConcurrencyGuard;
import com.guizhou.survey.exam.util.MojibakeRepair;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 姓名和地区先通过 auth 筛出用户 ID，再对答卷做数据库分页；分页后批量补用户摘要。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AdminAnswerServiceImpl implements AdminAnswerService {
    private final AnswerMapper answerMapper;
    private final AdminAnswerQuerySupport querySupport;
    private final ProfileAnswerCountService profileAnswerCountService;
    private final LatestAnswerCountService latestAnswerCountService;
    private final QueryConcurrencyGuard queryGuard;
    private final QuestionClient questionClient;
    private final ObjectMapper objectMapper;

    @Override
    public AnswerPageVO page(AnswerPageRequestDTO query) {
        requireAdmin("仅管理员可查询答题记录");
        return queryGuard.answer(() -> pageInternal(query));
    }

    private AnswerPageVO pageInternal(AnswerPageRequestDTO query) {
        List<SchoolScopeVO> scopes = querySupport.scopeSchools();
        if (querySupport.hasProfileFilter(query) || scopes != null) {
            return pageByProfile(query, scopes);
        }

        long total = query.getKnownTotal() != null
                ? query.getKnownTotal()
                : latestAnswerCountService.count(query.getUserId(), query.getQuestionnaireId());
        if (total == 0) {
            return new AnswerPageVO(0, List.of());
        }

        long totalPages = (total + query.getSize() - 1) / query.getSize();
        int pageNo = (int) Math.min(query.getPage(), totalPages);
        long offset = (long) (pageNo - 1) * query.getSize();
        if (offset >= total) {
            return new AnswerPageVO(total, List.of());
        }
        int limit = (int) Math.min(query.getSize(), total - offset);
        boolean reverse = offset > total / 2;
        long pageOffset = reverse ? total - offset - limit : offset;
        List<Long> pageIds = reverse
                ? answerMapper.selectLatestIdsAscending(
                        query.getUserId(), query.getQuestionnaireId(), pageOffset, limit)
                : answerMapper.selectLatestIdsDescending(
                        query.getUserId(), query.getQuestionnaireId(), pageOffset, limit);
        if (reverse) {
            pageIds = new ArrayList<>(pageIds);
            Collections.reverse(pageIds);
        }
        return buildPage(total, pageIds);
    }

    /**
     * 姓名、学校、地区条件直接在数据库内关联 auth 名单。
     *
     * <p>不再把命中用户批量拉回应用拼 IN，因此不会因为命中超过 5000 人而拒绝查询。
     * 页面 ID 仍强制走答卷时间索引，回表和用户摘要批量处理与普通分页共用。
     */
    private AnswerPageVO pageByProfile(AnswerPageRequestDTO query, List<SchoolScopeVO> scopes) {
        String realName = StringUtils.trimWhitespace(query.getRealName());
        String schoolName = StringUtils.trimWhitespace(query.getSchoolName());
        String city = StringUtils.trimWhitespace(query.getCity());
        String county = StringUtils.trimWhitespace(query.getCounty());
        long total = query.getKnownTotal() != null
                ? query.getKnownTotal()
                : profileAnswerCountService.count(
                        query.getUserId(), query.getQuestionnaireId(),
                        realName, schoolName, city, county, scopes);
        if (total == 0) {
            return new AnswerPageVO(0, List.of());
        }

        long totalPages = (total + query.getSize() - 1) / query.getSize();
        int pageNo = (int) Math.min(query.getPage(), totalPages);
        long offset = (long) (pageNo - 1) * query.getSize();
        if (offset >= total) {
            return new AnswerPageVO(total, List.of());
        }
        int limit = (int) Math.min(query.getSize(), total - offset);
        boolean reverse = offset > total / 2;
        long pageOffset = reverse ? total - offset - limit : offset;
        List<Long> pageIds = reverse
                ? answerMapper.selectLatestIdsByProfileAscending(
                        query.getUserId(), query.getQuestionnaireId(),
                        realName, schoolName, city, county, scopes, pageOffset, limit)
                : answerMapper.selectLatestIdsByProfileDescending(
                        query.getUserId(), query.getQuestionnaireId(),
                        realName, schoolName, city, county, scopes, pageOffset, limit);
        if (reverse) {
            pageIds = new ArrayList<>(pageIds);
            Collections.reverse(pageIds);
        }
        return buildPage(total, pageIds);
    }

    private AnswerPageVO buildPage(long total, List<Long> pageIds) {
        List<Answer> records = pageIds.isEmpty() ? List.of()
                : answerMapper.selectList(new LambdaQueryWrapper<Answer>()
                        .select(Answer::getId, Answer::getUserId,
                                Answer::getQuestionnaireId, Answer::getCreateTime)
                        .in(Answer::getId, pageIds)
                        .orderByDesc(Answer::getCreateTime, Answer::getId));
        if (!records.isEmpty()) {
            Map<Long, Answer> answerById = records.stream()
                    .collect(Collectors.toMap(Answer::getId, answer -> answer));
            records = pageIds.stream().map(answerById::get)
                    .filter(Objects::nonNull).toList();
        }
        if (records.isEmpty()) {
            return new AnswerPageVO(total, List.of());
        }

        // 分页后再批量取用户摘要：一次 RPC 拿全页的人，而不是每行一次（N+1）。
        // 用户可能在 auth 侧被删除，取不到就保留该行、字段留空，属于正常数据而非异常。
        List<Long> userIds = records.stream().map(Answer::getUserId).distinct().toList();
        Map<Long, UserBriefVO> userById = querySupport.usersByIds(userIds);
        // 问卷名以 question 服务为准，不依赖前端另行按角色映射拼出来的问卷选项。
        // 换名失败只影响显示，不能让整页答卷查不出来，前端会退回「问卷 #id」。
        List<Integer> questionnaireIds = records.stream()
                .map(Answer::getQuestionnaireId).distinct().toList();
        Map<Integer, String> questionnaireNames = new HashMap<>();
        try {
            questionnaireNames.putAll(querySupport.questionnaireNames(questionnaireIds));
        } catch (RuntimeException e) {
            log.warn("问卷名称读取失败，答卷列表按问卷编号展示：{}", e.getMessage());
        }

        List<AnswerPageVO.Item> rows = records.stream().map(answer -> {
            AnswerPageVO.Item item = new AnswerPageVO.Item(
                    answer.getId(), answer.getUserId(), answer.getQuestionnaireId(), answer.getCreateTime());
            item.setQuestionnaireName(questionnaireNames.get(answer.getQuestionnaireId()));
            UserBriefVO brief = userById.get(answer.getUserId());
            if (brief != null) {
                item.setAccount(brief.getUsername());
                item.setName(brief.getRealName());
                item.setSchoolName(brief.getSchoolName());
                item.setRegionName(regionName(brief));
            }
            return item;
        }).toList();
        return new AnswerPageVO(total, rows);
    }

    @Override
    public UnsubmittedPageVO pageUnsubmitted(UnsubmittedPageRequestDTO query) {
        requireAdmin(PermissionCodes.ANSWER_UNSUBMITTED, "仅授权管理员可查询未答卷人员");
        return queryGuard.answer(() -> pageUnsubmittedInternal(query));
    }

    private UnsubmittedPageVO pageUnsubmittedInternal(UnsubmittedPageRequestDTO query) {
        AdminAnswerQuerySupport.UnsubmittedPageResult pageResult =
                querySupport.unsubmittedPage(query);
        Long total = pageResult.total();
        if (pageResult.totalKnown() && total != null && total == 0) {
            return new UnsubmittedPageVO(0L, true, List.of(), pageResult.hasNext());
        }
        List<UnsubmittedAssignment> pageAssignments = pageResult.assignments();
        if (pageAssignments.isEmpty()) {
            return new UnsubmittedPageVO(total, pageResult.totalKnown(), List.of(), pageResult.hasNext());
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
                item.setRegionName(regionName(brief));
            }
            return item;
        }).toList();

        return new UnsubmittedPageVO(total, pageResult.totalKnown(), rows, pageResult.hasNext());
    }

    @Override
    public UnsubmittedCountVO countUnsubmitted(UnsubmittedPageRequestDTO query) {
        requireAdmin(PermissionCodes.ANSWER_UNSUBMITTED, "仅授权管理员可查询未答卷人员");
        return queryGuard.answer(() -> countUnsubmittedInternal(query));
    }

    private UnsubmittedCountVO countUnsubmittedInternal(UnsubmittedPageRequestDTO query) {
        AdminAnswerQuerySupport.UnsubmittedCountResult result =
                querySupport.countUnsubmitted(query);
        List<UnsubmittedCountVO.QuestionnaireCount> counts = result.counts().stream()
                .map(count -> new UnsubmittedCountVO.QuestionnaireCount(
                        count.questionnaireId(), count.total()))
                .toList();
        return new UnsubmittedCountVO(result.total(), counts);
    }

    @Override
    public AnswerDetailVO getDetail(Long answerId) {
        requireAdmin("仅管理员可查看答卷详情");

        List<SchoolScopeVO> scopes = querySupport.scopeSchools();
        Answer answer = answerMapper.selectById(answerId);
        if (answer == null) {
            throw new BizException(ResultCode.NOT_FOUND, "答卷不存在");
        }

        UserBriefVO userBrief = querySupport.usersByIds(List.of(answer.getUserId())).get(answer.getUserId());
        if (scopes != null && !inScope(userBrief, scopes)) {
            throw new BizException(ResultCode.NOT_FOUND, "答卷不存在");
        }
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

    /** 网关允许答卷者进入 /api/exam/**，管理端查询必须在访问数据库前再次校验角色。 */
    private void requireAdmin(String message) {
        requireAdmin(PermissionCodes.ANSWER_VIEW, message);
    }

    private void requireAdmin(String permission, String message) {
        LoginUser user = UserContext.require();
        if (!PermissionChecker.has(user, permission)) {
            throw new BizException(ResultCode.FORBIDDEN, message);
        }
    }

    private String regionName(UserBriefVO user) {
        String value = Stream.of(user.getCity(), user.getCounty())
                .filter(StringUtils::hasText)
                .collect(Collectors.joining(" / "));
        return StringUtils.hasText(value) ? value : null;
    }

    private boolean inScope(UserBriefVO user, List<SchoolScopeVO> scopes) {
        return user != null && scopes.stream().anyMatch(scope ->
                Objects.equals(user.getCity(), scope.getCity())
                        && Objects.equals(user.getCounty(), scope.getCounty())
                        && Objects.equals(user.getSchoolName(), scope.getSchool()));
    }

}
