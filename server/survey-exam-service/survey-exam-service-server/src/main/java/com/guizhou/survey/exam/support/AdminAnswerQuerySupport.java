package com.guizhou.survey.exam.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** 管理端答卷筛选与未答卷差集，分页和导出共用，禁止两套口径漂移。 */
@Component
public class AdminAnswerQuerySupport {
    private static final int USER_BATCH_SIZE = 1000;
    private static final int USER_PAGE_SIZE = 5000;
    private static final int MAX_FILTERED_USER_COUNT = 5000;
    private static final int UNSUBMITTED_COUNT_BUCKETS = 4;
    private static final long PARALLEL_COUNT_MIN_CANDIDATES = 10_000L;
    private static final long DIRECT_PAGE_MAX_OFFSET = 50_000L;

    private final AnswerMapper answerMapper;
    private final UnsubmittedAnswerMapper unsubmittedAnswerMapper;
    private final AuthUserClient authUserClient;
    private final QuestionClient questionClient;
    private final TaskExecutor unsubmittedQueryExecutor;

    public AdminAnswerQuerySupport(
            AnswerMapper answerMapper,
            UnsubmittedAnswerMapper unsubmittedAnswerMapper,
            AuthUserClient authUserClient,
            QuestionClient questionClient,
            @Qualifier("unsubmittedQueryExecutor") TaskExecutor unsubmittedQueryExecutor) {
        this.answerMapper = answerMapper;
        this.unsubmittedAnswerMapper = unsubmittedAnswerMapper;
        this.authUserClient = authUserClient;
        this.questionClient = questionClient;
        this.unsubmittedQueryExecutor = unsubmittedQueryExecutor;
    }

    /**
     * 解析已答卷查询中的用户条件。返回 null 表示不限制用户，空列表表示确定无命中。
     */
    public List<Long> matchedSubmittedUserIds(AnswerPageRequestDTO query) {
        boolean hasProfileFilter = StringUtils.hasText(query.getRealName())
                || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty())
                || StringUtils.hasText(query.getSchoolName());
        if (!hasProfileFilter) {
            return null;
        }

        ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
        userQuery.setRealName(normalize(query.getRealName()));
        userQuery.setCity(normalize(query.getCity()));
        userQuery.setCounty(normalize(query.getCounty()));
        userQuery.setSchoolName(normalize(query.getSchoolName()));
        userQuery.setQuestionnaireId(query.getQuestionnaireId());
        // 多取一条只用于判断超限，绝不把百万级用户 ID 塞进 answer 的 IN 条件。
        userQuery.setLimit(MAX_FILTERED_USER_COUNT + 1);
        List<Long> candidates = authUserClient.listIdsByCondition(userQuery).orThrow();
        if (candidates.size() > MAX_FILTERED_USER_COUNT) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "筛选命中超过5000人，请继续缩小姓名、地区或学校范围");
        }
        return candidates;
    }

    /**
     * 直接反连接当前应签名单与答卷表，实时返回总数和当前页。
     *
     * <p>当前问卷映射到单个角色时，直接沿 (role_id,status,id) 读取，避免先 JOIN
     * 角色映射再对整批结果做临时表排序；页面查询和精确计数并行执行。
     */
    public UnsubmittedPageResult unsubmittedPage(UnsubmittedPageRequestDTO query) {
        int pageSize = query.getSize() == null || query.getSize() < 1
                ? 20 : Math.min(query.getSize(), 200);
        int pageNo = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        List<Integer> questionnaireIds = questionnaireIds(query);
        if (questionnaireIds.size() != 1) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "未答卷分页一次只能查询一份问卷，请先选择问卷");
        }
        Integer questionnaireId = questionnaireIds.getFirst();
        List<Integer> roleIds = unsubmittedAnswerMapper.selectRoleIds(questionnaireId);
        if (roleIds.isEmpty()) {
            return new UnsubmittedPageResult(0, List.of());
        }

        long offset = (long) (pageNo - 1) * pageSize;
        long requestedOffset = offset;
        Long candidateCount = roleIds.size() == 1 && !hasProfileFilter(query)
                ? unsubmittedAnswerMapper.countCandidatesByRole(roleIds.getFirst()) : null;
        if (candidateCount != null && candidateCount == 0) {
            return new UnsubmittedPageResult(0, List.of());
        }

        boolean deferPageForPartition = candidateCount != null
                && candidateCount >= PARALLEL_COUNT_MIN_CANDIDATES
                && requestedOffset >= DIRECT_PAGE_MAX_OFFSET;
        CompletableFuture<List<Long>> pageFuture = deferPageForPartition
                ? null
                : CompletableFuture.supplyAsync(
                        () -> selectUnsubmittedPage(
                                query, questionnaireId, roleIds, requestedOffset, pageSize),
                        unsubmittedQueryExecutor);
        UnsubmittedCountPlan countPlan = countUnsubmitted(
                query, questionnaireId, roleIds, candidateCount);
        long total = countPlan.total();
        List<Long> pageUserIds = pageFuture == null ? List.of() : pageFuture.join();
        if (total > 0 && pageUserIds.isEmpty()) {
            long effectiveOffset = Math.min(
                    requestedOffset, ((total - 1) / pageSize) * pageSize);
            pageUserIds = countPlan.hasBuckets()
                    ? selectLocalizedPage(
                            questionnaireId, roleIds.getFirst(), countPlan,
                            effectiveOffset, pageSize)
                    : selectUnsubmittedPage(
                            query, questionnaireId, roleIds, effectiveOffset, pageSize);
            if (pageUserIds.isEmpty() && countPlan.hasBuckets()) {
                // 计数与取页之间若刚好有人交卷，分区偏移可能变化；回退到精确索引分页。
                pageUserIds = selectUnsubmittedPage(
                        query, questionnaireId, roleIds, effectiveOffset, pageSize);
            }
        }
        List<UnsubmittedAssignment> assignments = pageUserIds.stream()
                .map(userId -> new UnsubmittedAssignment(questionnaireId, userId))
                .toList();
        return new UnsubmittedPageResult(total, assignments);
    }

    /**
     * 单次流式扫描全部未答卷组合；调用方负责按批消费，避免在内存构造完整差集。
     */
    public void forEachUnsubmittedAssignment(
            UnsubmittedPageRequestDTO query,
            Consumer<UnsubmittedAssignment> consumer) {
        List<Integer> questionnaireIds = questionnaireIds(query);
        for (Integer questionnaireId : questionnaireIds) {
            Long afterId = 0L;
            while (true) {
                ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
                userQuery.setQuestionnaireId(questionnaireId);
                userQuery.setRealName(normalize(query.getRealName()));
                userQuery.setCity(normalize(query.getCity()));
                userQuery.setCounty(normalize(query.getCounty()));
                userQuery.setSchoolName(normalize(query.getSchoolName()));
                userQuery.setAfterId(afterId);
                userQuery.setLimit(USER_PAGE_SIZE);
                List<Long> userIds = authUserClient.listIdsByCondition(userQuery).orThrow();
                if (userIds.isEmpty()) {
                    break;
                }

                Set<Long> submittedIds = submittedUserIds(questionnaireId, userIds);
                for (Long userId : userIds) {
                    if (!submittedIds.contains(userId)) {
                        consumer.accept(new UnsubmittedAssignment(questionnaireId, userId));
                    }
                }

                afterId = userIds.get(userIds.size() - 1);
                if (userIds.size() < USER_PAGE_SIZE) {
                    break;
                }
            }
        }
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
            throw new BizException(ResultCode.BIZ_ERROR, "请至少选择一份问卷");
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
            long offset,
            int limit) {
        if (roleIds.size() == 1) {
            return unsubmittedAnswerMapper.selectPageByRole(
                    questionnaireId, roleIds.getFirst(),
                    normalize(query.getRealName()), normalize(query.getCity()),
                    normalize(query.getCounty()), normalize(query.getSchoolName()),
                    offset, limit);
        }
        return unsubmittedAnswerMapper.selectPage(
                questionnaireId, normalize(query.getRealName()), normalize(query.getCity()),
                normalize(query.getCounty()), normalize(query.getSchoolName()), offset, limit);
    }

    private UnsubmittedCountPlan countUnsubmitted(
            UnsubmittedPageRequestDTO query,
            Integer questionnaireId,
            List<Integer> roleIds,
            Long candidateCount) {
        if (roleIds.size() == 1) {
            Integer roleId = roleIds.getFirst();
            if (hasProfileFilter(query)) {
                return new UnsubmittedCountPlan(
                        unsubmittedAnswerMapper.countByRole(
                                questionnaireId, roleId,
                                normalize(query.getRealName()), normalize(query.getCity()),
                                normalize(query.getCounty()), normalize(query.getSchoolName())),
                        List.of(), List.of());
            }
            return countUnsubmittedByRoleParallel(
                    questionnaireId, roleId, candidateCount == null ? 0L : candidateCount);
        }
        return new UnsubmittedCountPlan(
                unsubmittedAnswerMapper.selectCount(
                        questionnaireId, normalize(query.getRealName()), normalize(query.getCity()),
                        normalize(query.getCounty()), normalize(query.getSchoolName())),
                List.of(), List.of());
    }

    /**
     * 按当前角色实际 ID 分位数切成四个连续范围并行计数。
     *
     * <p>分位边界来自覆盖索引上的 LIMIT 1，不依赖 ID 数值是否均匀，也不改变
     * 「应答名单实时减去已答卷」的统计口径。边界查询后的新增用户无论 ID 大小，
     * 都会落入四个互不重叠且覆盖完整 BIGINT UNSIGNED 范围的桶中。
     */
    private UnsubmittedCountPlan countUnsubmittedByRoleParallel(
            Integer questionnaireId, Integer roleId, long candidateCount) {
        if (candidateCount < PARALLEL_COUNT_MIN_CANDIDATES) {
            return new UnsubmittedCountPlan(
                    unsubmittedAnswerMapper.countByRole(
                            questionnaireId, roleId, null, null, null, null),
                    List.of(), List.of());
        }

        List<CompletableFuture<Long>> boundaryFutures = new ArrayList<>(
                UNSUBMITTED_COUNT_BUCKETS - 1);
        for (int bucket = 1; bucket < UNSUBMITTED_COUNT_BUCKETS; bucket++) {
            long boundaryOffset = candidateCount * bucket / UNSUBMITTED_COUNT_BUCKETS;
            boundaryFutures.add(CompletableFuture.supplyAsync(
                    () -> unsubmittedAnswerMapper.selectCandidateIdAtOffset(
                            roleId, boundaryOffset),
                    unsubmittedQueryExecutor));
        }

        List<Long> boundaries = boundaryFutures.stream()
                .map(CompletableFuture::join)
                .toList();
        if (boundaries.stream().anyMatch(Objects::isNull)
                || new HashSet<>(boundaries).size() != boundaries.size()
                || !isStrictlyIncreasing(boundaries)) {
            return new UnsubmittedCountPlan(
                    unsubmittedAnswerMapper.countByRole(
                            questionnaireId, roleId, null, null, null, null),
                    List.of(), List.of());
        }

        List<CompletableFuture<Long>> countFutures = new ArrayList<>(
                UNSUBMITTED_COUNT_BUCKETS);
        long fromInclusive = 0L;
        for (int bucket = 0; bucket < UNSUBMITTED_COUNT_BUCKETS; bucket++) {
            long lowerBound = fromInclusive;
            Long upperBound = bucket < boundaries.size() ? boundaries.get(bucket) : null;
            countFutures.add(CompletableFuture.supplyAsync(
                    () -> unsubmittedAnswerMapper.countByRoleIdRange(
                            questionnaireId, roleId, null, null, null, null,
                            lowerBound, upperBound),
                    unsubmittedQueryExecutor));
            if (upperBound != null) {
                fromInclusive = upperBound;
            }
        }
        List<Long> bucketCounts = countFutures.stream()
                .map(CompletableFuture::join)
                .toList();
        long total = bucketCounts.stream().reduce(0L, Math::addExact);
        return new UnsubmittedCountPlan(total, boundaries, bucketCounts);
    }

    private List<Long> selectLocalizedPage(
            Integer questionnaireId,
            Integer roleId,
            UnsubmittedCountPlan plan,
            long offset,
            int limit) {
        long remainingOffset = offset;
        for (int bucket = 0; bucket < plan.bucketCounts().size(); bucket++) {
            long bucketCount = plan.bucketCounts().get(bucket);
            if (remainingOffset >= bucketCount) {
                remainingOffset -= bucketCount;
                continue;
            }
            long fromInclusive = bucket == 0 ? 0L : plan.boundaries().get(bucket - 1);
            Long toExclusive = bucket < plan.boundaries().size()
                    ? plan.boundaries().get(bucket) : null;
            return unsubmittedAnswerMapper.selectPageByRoleIdRange(
                    questionnaireId, roleId, null, null, null, null,
                    fromInclusive, toExclusive, remainingOffset, limit);
        }
        return List.of();
    }

    private boolean hasProfileFilter(UnsubmittedPageRequestDTO query) {
        return StringUtils.hasText(query.getRealName())
                || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty())
                || StringUtils.hasText(query.getSchoolName());
    }

    private boolean isStrictlyIncreasing(List<Long> values) {
        for (int i = 1; i < values.size(); i++) {
            if (values.get(i) <= values.get(i - 1)) {
                return false;
            }
        }
        return true;
    }

    private Set<Long> submittedUserIds(Integer questionnaireId, List<Long> shouldAnswerIds) {
        Set<Long> submitted = new HashSet<>();
        for (int from = 0; from < shouldAnswerIds.size(); from += USER_BATCH_SIZE) {
            List<Long> batch = shouldAnswerIds.subList(
                    from, Math.min(from + USER_BATCH_SIZE, shouldAnswerIds.size()));
            answerMapper.selectList(new LambdaQueryWrapper<Answer>()
                            .select(Answer::getUserId)
                            .eq(Answer::getQuestionnaireId, questionnaireId)
                            .in(Answer::getUserId, batch))
                    .stream()
                    .map(Answer::getUserId)
                    .forEach(submitted::add);
        }
        return submitted;
    }

    private String normalize(String value) {
        return StringUtils.trimWhitespace(value);
    }

    /** 问卷与用户组合的唯一键。 */
    public record UnsubmittedAssignment(Integer questionnaireId, Long userId) {
    }

    /** 当前页记录 + 精确未答卷总数。 */
    public record UnsubmittedPageResult(
            long total, List<UnsubmittedAssignment> assignments) {
    }

    /** 当前精确总数及四个连续 ID 分区的边界、计数；无分区时后两项为空。 */
    private record UnsubmittedCountPlan(
            long total, List<Long> boundaries, List<Long> bucketCounts) {

        boolean hasBuckets() {
            return !boundaries.isEmpty()
                    && bucketCounts.size() == UNSUBMITTED_COUNT_BUCKETS;
        }
    }
}
