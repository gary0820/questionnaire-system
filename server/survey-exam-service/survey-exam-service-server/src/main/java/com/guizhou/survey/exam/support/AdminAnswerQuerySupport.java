package com.guizhou.survey.exam.support;

import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/** 管理端答卷筛选与未答卷差集，分页和导出共用，禁止两套口径漂移。 */
@Component
public class AdminAnswerQuerySupport {
    private static final int USER_BATCH_SIZE = 1000;
    private static final long DIRECT_PAGE_MAX_OFFSET = 50_000L;
    private static final long GLOBAL_COUNT_LOOKUP_OFFSET = 1_000_000L;

    private final AnswerMapper answerMapper;
    private final UnsubmittedAnswerMapper unsubmittedAnswerMapper;
    private final AuthUserClient authUserClient;
    private final QuestionClient questionClient;
    private final AnswerDataScopeService answerDataScopeService;
    private final ScopedSummaryCache scopedSummaryCache;
    private final TaskExecutor unsubmittedQueryExecutor;

    public AdminAnswerQuerySupport(
            AnswerMapper answerMapper,
            UnsubmittedAnswerMapper unsubmittedAnswerMapper,
            AuthUserClient authUserClient,
            QuestionClient questionClient,
            AnswerDataScopeService answerDataScopeService,
            ScopedSummaryCache scopedSummaryCache,
            @Qualifier("unsubmittedQueryExecutor") TaskExecutor unsubmittedQueryExecutor) {
        this.answerMapper = answerMapper;
        this.unsubmittedAnswerMapper = unsubmittedAnswerMapper;
        this.authUserClient = authUserClient;
        this.questionClient = questionClient;
        this.answerDataScopeService = answerDataScopeService;
        this.scopedSummaryCache = scopedSummaryCache;
        this.unsubmittedQueryExecutor = unsubmittedQueryExecutor;
    }

    /** 当前账号可统计学校；null 表示全部机构。 */
    public List<SchoolScopeVO> scopeSchools() {
        return answerDataScopeService.scopedSchools();
    }

    /**
     * 返回当前应填名单中的未答卷当前页。
     *
     * <p>分页接口不等待全量精确统计，避免“全部问卷”把十几份问卷的计数串在首屏请求里。
     * 精确总数由独立接口返回；多取一行用于判断是否存在下一页。
     */
    public UnsubmittedPageResult unsubmittedPage(UnsubmittedPageRequestDTO query) {
        List<SchoolScopeVO> scopes = scopeSchools();
        int pageSize = query.getSize() == null || query.getSize() < 1
                ? 20 : Math.min(query.getSize(), 200);
        int pageNo = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        List<Integer> questionnaireIds = questionnaireIds(query, scopes);
        int fetchSize = pageSize + 1;
        UnsubmittedPageResult page;
        if (questionnaireIds.size() != 1) {
            page = unsubmittedMultiQuestionnairePage(
                    query, scopes, questionnaireIds, pageNo, pageSize, fetchSize);
        } else {
            Integer questionnaireId = questionnaireIds.getFirst();
            List<Integer> roleIds = unsubmittedAnswerMapper.selectRoleIds(questionnaireId);
            if (roleIds.isEmpty()) {
                return new UnsubmittedPageResult(0L, true, List.of());
            }
            long offset = (long) (pageNo - 1) * pageSize;
            List<Long> pageUserIds = selectUnsubmittedPage(
                    query, questionnaireId, roleIds, scopes, offset, fetchSize);
            page = new UnsubmittedPageResult(
                    null,
                    false,
                    pageUserIds.stream()
                            .map(userId -> new UnsubmittedAssignment(questionnaireId, userId))
                            .toList());
        }

        List<UnsubmittedAssignment> assignments = page.assignments();
        boolean hasNext = assignments.size() > pageSize;
        if (hasNext) {
            assignments = List.copyOf(assignments.subList(0, pageSize));
        }
        return new UnsubmittedPageResult(page.total(), page.totalKnown(), assignments, hasNext);
    }

    /**
     * 全部或指定多份问卷的分页。
     *
     * <p>第 1 页直接从第一份有数据的问卷读取；深页才逐卷累计精确数量定位。
     * 该路径不等待全量总数，总数由 {@link #countUnsubmitted(UnsubmittedPageRequestDTO)} 单独返回。
     */
    private UnsubmittedPageResult unsubmittedMultiQuestionnairePage(
            UnsubmittedPageRequestDTO query,
            List<SchoolScopeVO> scopes,
            List<Integer> questionnaireIds,
            int pageNo,
            int pageSize,
            int fetchSize) {
        if (questionnaireIds.isEmpty()) {
            return new UnsubmittedPageResult(0L, true, List.of());
        }
        // 多取一行只用于判断是否有下一页，偏移量仍按用户选择的每页条数计算。
        long requestedOffset = (long) (pageNo - 1) * pageSize;
        if (requestedOffset >= GLOBAL_COUNT_LOOKUP_OFFSET) {
            UnsubmittedCountResult countResult = countUnsubmitted(query, scopes);
            long total = countResult.total();
            if (total == 0) {
                return new UnsubmittedPageResult(0L, true, List.of());
            }
            long effectiveOffset = Math.min(
                    requestedOffset, ((total - 1) / pageSize) * pageSize);
            return new UnsubmittedPageResult(total, true,
                    readGlobalPageWithCounts(
                            query, scopes, countResult.counts(), effectiveOffset, fetchSize));
        }
        if (requestedOffset < DIRECT_PAGE_MAX_OFFSET) {
            return new UnsubmittedPageResult(null, false, readGlobalPage(
                    query, scopes, questionnaireIds, requestedOffset, fetchSize));
        }

        long skipped = 0L;
        for (int index = 0; index < questionnaireIds.size(); index++) {
            Integer questionnaireId = questionnaireIds.get(index);
            long questionnaireTotal = countQuestionnaireSimple(query, questionnaireId, scopes);
            if (requestedOffset >= skipped + questionnaireTotal) {
                skipped += questionnaireTotal;
                continue;
            }
            long localOffset = requestedOffset - skipped;
            List<UnsubmittedAssignment> rows = readQuestionnairePage(
                    query, scopes, questionnaireId, localOffset, fetchSize);
            if (rows.size() < fetchSize) {
                rows = new ArrayList<>(rows);
                fillFollowingQuestionnaires(
                        query, scopes, questionnaireIds, index + 1, rows, fetchSize);
            }
            return new UnsubmittedPageResult(null, false, rows);
        }

        if (skipped == 0) {
            return new UnsubmittedPageResult(0L, true, List.of());
        }
        long lastPageOffset = ((skipped - 1) / pageSize) * pageSize;
        return new UnsubmittedPageResult(skipped, true, readGlobalPage(
                query, scopes, questionnaireIds, lastPageOffset, fetchSize));
    }

    private List<UnsubmittedAssignment> readGlobalPageWithCounts(
            UnsubmittedPageRequestDTO query,
            List<SchoolScopeVO> scopes,
            List<QuestionnaireCount> counts,
            long offset,
            int pageSize) {
        long skipped = 0L;
        for (int index = 0; index < counts.size(); index++) {
            QuestionnaireCount count = counts.get(index);
            if (offset >= skipped + count.total()) {
                skipped += count.total();
                continue;
            }
            List<UnsubmittedAssignment> rows = new ArrayList<>(
                    readQuestionnairePage(
                            query, scopes, count.questionnaireId(), offset - skipped, pageSize));
            if (rows.size() < pageSize) {
                List<Integer> followingIds = counts.subList(index + 1, counts.size()).stream()
                        .map(QuestionnaireCount::questionnaireId)
                        .toList();
                fillFollowingQuestionnaires(query, scopes, followingIds, 0, rows, pageSize);
            }
            return rows;
        }
        return List.of();
    }

    private List<UnsubmittedAssignment> readGlobalPage(
            UnsubmittedPageRequestDTO query,
            List<SchoolScopeVO> scopes,
            List<Integer> questionnaireIds,
            long offset,
            int pageSize) {
        if (offset == 0) {
            List<UnsubmittedAssignment> rows = new ArrayList<>(pageSize);
            fillFollowingQuestionnaires(query, scopes, questionnaireIds, 0, rows, pageSize);
            return rows;
        }

        // 常见翻页仍停留在第一份问卷，直接读取可避免为了第 2 页先做整卷计数。
        Integer firstQuestionnaireId = questionnaireIds.getFirst();
        List<UnsubmittedAssignment> firstQuestionnaireRows = new ArrayList<>(readQuestionnairePage(
                query, scopes, firstQuestionnaireId, offset, pageSize));
        if (!firstQuestionnaireRows.isEmpty()) {
            if (firstQuestionnaireRows.size() < pageSize) {
                fillFollowingQuestionnaires(
                        query, scopes, questionnaireIds, 1, firstQuestionnaireRows, pageSize);
            }
            return firstQuestionnaireRows;
        }

        long skipped = 0L;
        for (int index = 0; index < questionnaireIds.size(); index++) {
            Integer questionnaireId = questionnaireIds.get(index);
            long questionnaireTotal = countQuestionnaireSimple(query, questionnaireId, scopes);
            if (offset >= skipped + questionnaireTotal) {
                skipped += questionnaireTotal;
                continue;
            }
            List<UnsubmittedAssignment> rows = new ArrayList<>(
                    readQuestionnairePage(
                            query, scopes, questionnaireId, offset - skipped, pageSize));
            if (rows.size() < pageSize) {
                fillFollowingQuestionnaires(
                        query, scopes, questionnaireIds, index + 1, rows, pageSize);
            }
            return rows;
        }
        return List.of();
    }

    private void fillFollowingQuestionnaires(
            UnsubmittedPageRequestDTO query,
            List<SchoolScopeVO> scopes,
            List<Integer> questionnaireIds,
            int fromIndex,
            List<UnsubmittedAssignment> rows,
            int pageSize) {
        for (int index = fromIndex; index < questionnaireIds.size() && rows.size() < pageSize; index++) {
            rows.addAll(readQuestionnairePage(
                    query, scopes, questionnaireIds.get(index), 0L, pageSize - rows.size()));
        }
    }

    private List<UnsubmittedAssignment> readQuestionnairePage(
            UnsubmittedPageRequestDTO query,
            List<SchoolScopeVO> scopes,
            Integer questionnaireId,
            long offset,
            int limit) {
        List<Integer> roleIds = unsubmittedAnswerMapper.selectRoleIds(questionnaireId);
        return selectUnsubmittedPage(query, questionnaireId, roleIds, scopes, offset, limit).stream()
                .map(userId -> new UnsubmittedAssignment(questionnaireId, userId))
                .toList();
    }

    /**
     * 并行返回全部匹配问卷的精确未答数量。
     */
    public UnsubmittedCountResult countUnsubmitted(UnsubmittedPageRequestDTO query) {
        return countUnsubmitted(query, scopeSchools());
    }

    /** 导出与分页复用同一批学校范围，避免重复跨服务解析。 */
    public UnsubmittedCountResult countUnsubmitted(
            UnsubmittedPageRequestDTO query, List<SchoolScopeVO> scopes) {
        List<Integer> questionnaireIds = questionnaireIds(query, scopes);
        List<CompletableFuture<QuestionnaireCount>> futures = questionnaireIds.stream()
                .map(questionnaireId -> CompletableFuture.supplyAsync(
                        () -> new QuestionnaireCount(
                                questionnaireId,
                                countQuestionnaireSimple(query, questionnaireId, scopes)),
                        unsubmittedQueryExecutor))
                .toList();
        List<QuestionnaireCount> counts = futures.stream()
                .map(CompletableFuture::join)
                .sorted(java.util.Comparator.comparing(QuestionnaireCount::questionnaireId))
                .toList();
        long total = counts.stream().mapToLong(QuestionnaireCount::total)
                .reduce(0L, Math::addExact);
        return new UnsubmittedCountResult(total, counts);
    }

    private long countQuestionnaireSimple(
            UnsubmittedPageRequestDTO query, Integer questionnaireId,
            List<SchoolScopeVO> scopes) {
        if (!hasProfileFilter(query) && scopes != null && scopes.size() == 1) {
            ScopedSummaryCache.SchoolSnapshot snapshot =
                    scopedSummaryCache.get(questionnaireId, scopes.getFirst());
            if (snapshot != null) {
                return Math.max(0L, snapshot.getTotal() - snapshot.getSubmitted());
            }
        }
        List<Integer> roleIds = unsubmittedAnswerMapper.selectRoleIds(questionnaireId);
        if (!hasProfileFilter(query)) {
            return countUnsubmittedFast(questionnaireId, roleIds, null, scopes);
        }
        if (roleIds.size() == 1) {
            return unsubmittedAnswerMapper.countByRole(
                    questionnaireId, roleIds.getFirst(), scopes,
                    normalize(query.getRealName()), normalize(query.getCity()),
                    normalize(query.getCounty()), normalize(query.getSchoolName()));
        }
        return unsubmittedAnswerMapper.selectCount(
                questionnaireId, scopes, normalize(query.getRealName()), normalize(query.getCity()),
                normalize(query.getCounty()), normalize(query.getSchoolName()));
    }

    public Map<Long, UserBriefVO> usersByIds(Collection<Long> userIds) {
        List<Long> distinctIds = userIds.stream().filter(Objects::nonNull).distinct().toList();
        Map<Long, UserBriefVO> users = new HashMap<>();
        for (int from = 0; from < distinctIds.size(); from += USER_BATCH_SIZE) {
            List<Long> batch = distinctIds.subList(from, Math.min(from + USER_BATCH_SIZE, distinctIds.size()));
            authUserClient.listByIds(new ArrayList<>(batch)).orThrow()
                    .forEach(user -> users.put(user.getId(), user));
        }
        return users;
    }

    public Map<Integer, String> questionnaireNames(List<Integer> questionnaireIds) {
        if (questionnaireIds.isEmpty()) {
            return Map.of();
        }
        List<QuestionnaireBriefDTO> briefs = questionClient.names(questionnaireIds).orThrow();
        return briefs.stream().collect(Collectors.toMap(
                QuestionnaireBriefDTO::getId, QuestionnaireBriefDTO::getName, (left, right) -> left));
    }

    public List<Integer> questionnaireIds(UnsubmittedPageRequestDTO query) {
        return questionnaireIds(query, scopeSchools());
    }

    public List<Integer> questionnaireIds(
            UnsubmittedPageRequestDTO query, List<SchoolScopeVO> scopes) {
        List<Integer> requested = query.getQuestionnaireIds();
        if (requested == null || requested.isEmpty()) {
            requested = query.getQuestionnaireId() == null ? List.of() : List.of(query.getQuestionnaireId());
        }
        List<Integer> normalized = requested.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        if (normalized.isEmpty()) {
            return unsubmittedAnswerMapper.selectMappedQuestionnaireIds(scopes);
        }
        if (normalized.stream().anyMatch(id -> id <= 0)) {
            throw new BizException(ResultCode.BIZ_ERROR, "问卷 ID 必须为正整数");
        }
        return normalized;
    }

    private List<Long> selectUnsubmittedPage(
            UnsubmittedPageRequestDTO query,
            Integer questionnaireId,
            List<Integer> roleIds,
            List<SchoolScopeVO> scopes,
            long offset,
            int limit) {
        if (roleIds.size() == 1) {
            return unsubmittedAnswerMapper.selectPageByRole(
                    questionnaireId, roleIds.getFirst(), scopes,
                    normalize(query.getRealName()), normalize(query.getCity()),
                    normalize(query.getCounty()), normalize(query.getSchoolName()),
                    offset, limit);
        }
        return unsubmittedAnswerMapper.selectPage(
                questionnaireId, scopes, normalize(query.getRealName()), normalize(query.getCity()),
                normalize(query.getCounty()), normalize(query.getSchoolName()), offset, limit);
    }

    private long countUnsubmitted(
            UnsubmittedPageRequestDTO query,
            Integer questionnaireId,
            List<Integer> roleIds,
            Long candidateCount,
            List<SchoolScopeVO> scopes) {
        if (roleIds.size() == 1) {
            Integer roleId = roleIds.getFirst();
            if (hasProfileFilter(query)) {
                return unsubmittedAnswerMapper.countByRole(
                        questionnaireId, roleId, scopes,
                        normalize(query.getRealName()), normalize(query.getCity()),
                        normalize(query.getCounty()), normalize(query.getSchoolName()));
            }
            return countUnsubmittedFast(questionnaireId, roleIds, candidateCount, scopes);
        }
        if (!hasProfileFilter(query)) {
            return countUnsubmittedFast(questionnaireId, roleIds, candidateCount, scopes);
        }
        return unsubmittedAnswerMapper.selectCount(
                questionnaireId, scopes,
                normalize(query.getRealName()), normalize(query.getCity()),
                normalize(query.getCounty()), normalize(query.getSchoolName()));
    }

    /**
     * 未答卷人数 = 当前应填有效人数 − 当前问卷去重已答人数。
     * 两个查询都能沿现有覆盖索引完成，避免逐人执行 NOT EXISTS 探测。
     */
    private long countUnsubmittedFast(
            Integer questionnaireId, List<Integer> roleIds,
            Long candidateCount, List<SchoolScopeVO> scopes) {
        long eligible;
        long answered;
        if (roleIds.size() == 1) {
            Integer roleId = roleIds.getFirst();
            eligible = candidateCount == null
                    ? unsubmittedAnswerMapper.countCandidatesByRole(roleId, scopes)
                    : candidateCount;
            answered = unsubmittedAnswerMapper.countAnsweredByRole(
                    questionnaireId, roleId, scopes);
        } else {
            eligible = unsubmittedAnswerMapper.countEligible(questionnaireId, scopes);
            answered = unsubmittedAnswerMapper.countAnswered(questionnaireId, scopes);
        }
        return answered >= eligible ? 0L : eligible - answered;
    }

    /** 是否使用了必须关联 auth 名单才能解析的答卷者资料条件。 */
    public boolean hasProfileFilter(AnswerPageRequestDTO query) {
        return StringUtils.hasText(query.getRealName())
                || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty())
                || StringUtils.hasText(query.getSchoolName());
    }

    private boolean hasProfileFilter(UnsubmittedPageRequestDTO query) {
        return StringUtils.hasText(query.getRealName())
                || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty())
                || StringUtils.hasText(query.getSchoolName());
    }

    private String normalize(String value) {
        return StringUtils.trimWhitespace(value);
    }

    /** 问卷与用户组合的唯一键。 */
    public record UnsubmittedAssignment(Integer questionnaireId, Long userId) {
    }

    /** 当前页记录；total 为空表示首屏未等待全量统计。 */
    public record UnsubmittedPageResult(
            Long total, boolean totalKnown, List<UnsubmittedAssignment> assignments, boolean hasNext) {

        public UnsubmittedPageResult(
                Long total, boolean totalKnown, List<UnsubmittedAssignment> assignments) {
            this(total, totalKnown, assignments, false);
        }
    }

    public record QuestionnaireCount(Integer questionnaireId, long total) {
    }

    public record UnsubmittedCountResult(long total, List<QuestionnaireCount> counts) {
    }

}
