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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
    private static final String QUESTIONNAIRE_TOTAL_CACHE_PREFIX =
            "survey:exam:answer:total:questionnaire:";
    private static final Duration ANSWER_TOTAL_CACHE_TTL = Duration.ofMinutes(10);
    private static final long ANSWER_TOTAL_INITIAL_DELAY_MILLIS = 5_000L;
    private static final long ANSWER_TOTAL_REFRESH_DELAY_MILLIS = 300_000L;
    private static final int PAGE_ANCHOR_BLOCK_SIZE = 100_000;
    private static final long PAGE_ANCHOR_INITIAL_DELAY_MILLIS = 10_000L;
    private static final long PAGE_ANCHOR_REFRESH_DELAY_MILLIS = 1_800_000L;
    private static final String PAGE_ANCHOR_KEY_PREFIX = "survey:exam:answer-page-anchors:v1:";
    private static final String PAGE_ANCHOR_LOCK_KEY = "survey:exam:answer-page-anchors:builder-lock";
    private static final String PAGE_ANCHOR_BUILT_AT_KEY =
            "survey:exam:answer-page-anchors:built-at";
    private static final Duration PAGE_ANCHOR_TTL = Duration.ofHours(2);
    private static final Duration PAGE_ANCHOR_LOCK_TTL = Duration.ofMinutes(30);

    private final AnswerMapper answerMapper;
    private final AdminAnswerQuerySupport querySupport;
    private final QuestionClient questionClient;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redis;

    /** 稀疏分页边界常驻内存，Redis 只负责跨实例共享和重启恢复。 */
    private final Map<String, List<AnswerPageAnchor>> pageAnchors = new ConcurrentHashMap<>();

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
        boolean questionnaireOnly = query.getUserId() == null
                && query.getQuestionnaireId() != null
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
        } else if (questionnaireOnly) {
            total = questionnaireTotal(query.getQuestionnaireId());
        } else {
            total = answerMapper.selectCount(wrapper);
        }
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
        String anchorScope = query.getUserId() == null && matchedUserIds == null
                ? (query.getQuestionnaireId() == null ? "all" : "q:" + query.getQuestionnaireId())
                : null;
        AnswerPageAnchor anchor = anchorScope == null ? null : findPageAnchor(anchorScope, offset, total);
        boolean reverse = anchor == null && offset > total / 2;
        long pageOffset;
        if (anchor != null) {
            pageOffset = offset - currentAnchorRank(anchor, total);
        } else {
            pageOffset = reverse ? total - offset - limit : offset;
        }
        wrapper.select(Answer::getId);
        if (anchor != null) {
            LocalDateTime boundaryTime = LocalDateTime.parse(
                    anchor.boundaryCreateTime(), DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            wrapper.and(condition -> condition
                    .lt(Answer::getCreateTime, boundaryTime)
                    .or(tie -> tie.eq(Answer::getCreateTime, boundaryTime)
                            .le(Answer::getId, anchor.boundaryId())));
        }
        if (reverse) {
            wrapper.orderByAsc(Answer::getCreateTime, Answer::getId);
        } else {
            wrapper.orderByDesc(Answer::getCreateTime, Answer::getId);
        }
        List<Long> pageIds = answerMapper.selectList(
                        wrapper.last("LIMIT " + limit + " OFFSET " + pageOffset))
                .stream().map(Answer::getId).toList();
        if (reverse) {
            pageIds = new ArrayList<>(pageIds);
            Collections.reverse(pageIds);
        }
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
                    .filter(java.util.Objects::nonNull).toList();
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

    /** 预热全局和各问卷的稀疏锚点；旧值在新列表完整生成后原子替换。 */
    @Scheduled(initialDelay = PAGE_ANCHOR_INITIAL_DELAY_MILLIS,
            fixedDelay = PAGE_ANCHOR_REFRESH_DELAY_MILLIS)
    public void refreshPageAnchors() {
        Boolean locked = null;
        try {
            locked = redis.opsForValue().setIfAbsent(
                    PAGE_ANCHOR_LOCK_KEY, "1", PAGE_ANCHOR_LOCK_TTL);
            if (!Boolean.TRUE.equals(locked)) {
                loadStoredPageAnchors();
                return;
            }
            String builtAt = redis.opsForValue().get(PAGE_ANCHOR_BUILT_AT_KEY);
            if (builtAt != null
                    && System.currentTimeMillis() - Long.parseLong(builtAt)
                    < PAGE_ANCHOR_REFRESH_DELAY_MILLIS) {
                loadStoredPageAnchors();
                return;
            }
            long total = answerMapper.selectCount(new LambdaQueryWrapper<>());
            publishPageAnchor("all", total, null);
            List<Integer> questionnaireIds = answerMapper.selectList(new LambdaQueryWrapper<Answer>()
                            .select(Answer::getQuestionnaireId)
                            .groupBy(Answer::getQuestionnaireId))
                    .stream().map(Answer::getQuestionnaireId).distinct().sorted().toList();
            for (Integer questionnaireId : questionnaireIds) {
                long questionnaireTotal = answerMapper.selectCount(
                        new LambdaQueryWrapper<Answer>()
                                .eq(Answer::getQuestionnaireId, questionnaireId));
                cacheQuestionnaireTotal(questionnaireId, questionnaireTotal);
                publishPageAnchor("q:" + questionnaireId,
                        questionnaireTotal, questionnaireId);
            }
            redis.opsForValue().set(PAGE_ANCHOR_BUILT_AT_KEY,
                    Long.toString(System.currentTimeMillis()), PAGE_ANCHOR_TTL);
        } catch (RuntimeException e) {
            log.warn("[答卷分页] 后台刷新锚点失败，继续使用旧锚点", e);
            loadStoredPageAnchors();
        } finally {
            if (Boolean.TRUE.equals(locked)) {
                try {
                    redis.delete(PAGE_ANCHOR_LOCK_KEY);
                } catch (RuntimeException e) {
                    log.warn("[答卷分页] 释放锚点构建锁失败，等待 TTL 自愈", e);
                }
            }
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
        if (pageResult.indexing()) {
            return new UnsubmittedPageVO(total, List.of(), true);
        }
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

        return new UnsubmittedPageVO(total, rows, false);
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

    private long questionnaireTotal(Integer questionnaireId) {
        String key = QUESTIONNAIRE_TOTAL_CACHE_PREFIX + questionnaireId;
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                return Long.parseLong(cached);
            }
        } catch (RuntimeException e) {
            log.warn("[答卷总数] 读取问卷缓存失败，降级查库。questionnaireId={}",
                    questionnaireId, e);
        }
        long total = answerMapper.selectCount(new LambdaQueryWrapper<Answer>()
                .eq(Answer::getQuestionnaireId, questionnaireId));
        cacheQuestionnaireTotal(questionnaireId, total);
        return total;
    }

    private void cacheQuestionnaireTotal(Integer questionnaireId, long total) {
        try {
            redis.opsForValue().set(QUESTIONNAIRE_TOTAL_CACHE_PREFIX + questionnaireId,
                    String.valueOf(total), ANSWER_TOTAL_CACHE_TTL);
        } catch (RuntimeException e) {
            log.warn("[答卷总数] 写入问卷缓存失败，不影响本次查询。questionnaireId={}",
                    questionnaireId, e);
        }
    }

    private void loadStoredPageAnchors() {
        List<Integer> questionnaireIds = answerMapper.selectList(new LambdaQueryWrapper<Answer>()
                        .select(Answer::getQuestionnaireId)
                        .groupBy(Answer::getQuestionnaireId))
                .stream().map(Answer::getQuestionnaireId).distinct().toList();
        loadStoredPageAnchor("all");
        questionnaireIds.forEach(id -> loadStoredPageAnchor("q:" + id));
    }

    private List<AnswerPageAnchor> loadStoredPageAnchor(String scope) {
        List<AnswerPageAnchor> cached = pageAnchors.get(scope);
        if (cached != null) {
            return cached;
        }
        try {
            String json = redis.opsForValue().get(PAGE_ANCHOR_KEY_PREFIX + scope);
            List<AnswerPageAnchor> anchors = json == null ? List.of()
                    : objectMapper.readValue(json, new TypeReference<List<AnswerPageAnchor>>() {});
            if (!anchors.isEmpty()) {
                pageAnchors.put(scope, anchors);
            }
            return anchors;
        } catch (Exception e) {
            log.warn("[答卷分页] 读取锚点失败，使用两阶段索引降级", e);
            return List.of();
        }
    }

    private void publishPageAnchor(String scope, long total, Integer questionnaireId) {
        List<AnswerPageAnchor> anchors = new ArrayList<>();
        long processed = 0;
        long blockNo = 0;
        LocalDateTime afterTime = null;
        Long afterId = null;
        while (processed + PAGE_ANCHOR_BLOCK_SIZE <= total) {
            final LocalDateTime boundaryTime = afterTime;
            final Long boundaryId = afterId;
            LambdaQueryWrapper<Answer> batchQuery = new LambdaQueryWrapper<Answer>()
                    .select(Answer::getId, Answer::getCreateTime)
                    .eq(questionnaireId != null, Answer::getQuestionnaireId, questionnaireId)
                    .and(boundaryTime != null, condition -> condition
                            .lt(Answer::getCreateTime, boundaryTime)
                            .or(tie -> tie.eq(Answer::getCreateTime, boundaryTime)
                                    .lt(Answer::getId, boundaryId)))
                    .orderByDesc(Answer::getCreateTime, Answer::getId)
                    .last("LIMIT " + PAGE_ANCHOR_BLOCK_SIZE);
            List<Answer> batch = answerMapper.selectList(batchQuery);
            if (batch.size() < PAGE_ANCHOR_BLOCK_SIZE) {
                break;
            }
            Answer boundary = batch.getLast();
            anchors.add(new AnswerPageAnchor(
                    blockNo,
                    PAGE_ANCHOR_BLOCK_SIZE,
                    boundary.getCreateTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                    boundary.getId(),
                    total));
            processed += PAGE_ANCHOR_BLOCK_SIZE;
            blockNo++;
            afterTime = boundary.getCreateTime();
            afterId = boundary.getId();
        }
        try {
            redis.opsForValue().set(PAGE_ANCHOR_KEY_PREFIX + scope,
                    objectMapper.writeValueAsString(anchors), PAGE_ANCHOR_TTL);
            pageAnchors.put(scope, List.copyOf(anchors));
        } catch (Exception e) {
            log.warn("[答卷分页] 发布锚点失败，保留旧锚点。scope={}", scope, e);
        }
    }

    private AnswerPageAnchor findPageAnchor(String scope, long offset, long total) {
        List<AnswerPageAnchor> anchors = loadStoredPageAnchor(scope);
        AnswerPageAnchor selected = null;
        for (AnswerPageAnchor anchor : anchors) {
            long rank = currentAnchorRank(anchor, total);
            if (rank > offset) {
                break;
            }
            selected = anchor;
        }
        return selected;
    }

    private long currentAnchorRank(AnswerPageAnchor anchor, long total) {
        long snapshotRank = (anchor.blockNo() + 1) * anchor.blockSize() - 1;
        return Math.max(0, snapshotRank + total - anchor.snapshotTotal());
    }

    private record AnswerPageAnchor(long blockNo, int blockSize, String boundaryCreateTime,
                                    long boundaryId, long snapshotTotal) {
    }
}
