package com.guizhou.survey.exam.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** 管理端答卷筛选与未答卷差集，分页和导出共用，禁止两套口径漂移。 */
@Component
@Slf4j
public class AdminAnswerQuerySupport {
    private static final int USER_BATCH_SIZE = 1000;
    private static final int USER_PAGE_SIZE = 5000;
    private static final int UNSUBMITTED_INDEX_CHUNK_SIZE = 5000;
    private static final int MAX_FILTERED_USER_COUNT = 5000;
    private static final String ALL_PROFILE_SCOPE = "all";
    public static final String UNSUBMITTED_VERSION_KEY_FORMAT =
            "survey:exam:unsubmitted-version:%d";
    private static final String UNSUBMITTED_INDEX_KEY_FORMAT =
            "survey:exam:{unsubmitted-%d}:%s";
    private static final Duration UNSUBMITTED_INDEX_TTL = Duration.ofMinutes(10);

    private final AnswerMapper answerMapper;
    private final AuthUserClient authUserClient;
    private final QuestionClient questionClient;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final ThreadPoolTaskExecutor unsubmittedIndexExecutor;

    public AdminAnswerQuerySupport(
            AnswerMapper answerMapper,
            AuthUserClient authUserClient,
            QuestionClient questionClient,
            StringRedisTemplate redis,
            ObjectMapper objectMapper,
            @Qualifier("unsubmittedIndexExecutor") ThreadPoolTaskExecutor unsubmittedIndexExecutor) {
        this.answerMapper = answerMapper;
        this.authUserClient = authUserClient;
        this.questionClient = questionClient;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.unsubmittedIndexExecutor = unsubmittedIndexExecutor;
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
     * 流式计算未答卷分页：扫描全部应签用户得到精确总数，但只保留当前页。
     * 这是管理端分页接口使用的路径，避免把数百万条 assignment 放入 JVM。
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
        boolean profileFiltered = hasProfileFilter(query);
        Integer questionnaireId = questionnaireIds.getFirst();
        String scope = profileFiltered ? filterScope(query) : ALL_PROFILE_SCOPE;
        UnsubmittedIndexMeta meta = loadUnsubmittedIndexMeta(questionnaireId, scope);
        if (meta != null && "READY".equals(meta.status())) {
            return readUnsubmittedIndexPage(questionnaireId, scope, meta,
                    (long) (pageNo - 1) * pageSize, pageSize);
        }
        String lockKey = indexBuildLockKey(questionnaireId, scope);
        boolean staleBuilding = meta != null && "BUILDING".equals(meta.status())
                && System.currentTimeMillis() - meta.updatedAt()
                > Duration.ofMinutes(2).toMillis();
        if (staleBuilding) {
            redis.delete(lockKey);
        }
        boolean buildActive = Boolean.TRUE.equals(redis.hasKey(lockKey));
        if (profileFiltered && !buildActive) {
            List<Long> filteredUserIds = listFilteredShouldAnswerIds(query, questionnaireId);
            if (filteredUserIds.size() <= MAX_FILTERED_USER_COUNT) {
                return filteredPage(questionnaireId, filteredUserIds,
                        (long) (pageNo - 1) * pageSize, pageSize);
            }
        }
        if (meta == null || staleBuilding || !buildActive) {
            startUnsubmittedIndexBuild(query, questionnaireId, scope, lockKey);
        }
        return new UnsubmittedPageResult(0, List.of(), true);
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

    private List<Long> listFilteredShouldAnswerIds(
            UnsubmittedPageRequestDTO query, Integer questionnaireId) {
        ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
        userQuery.setQuestionnaireId(questionnaireId);
        userQuery.setRealName(normalize(query.getRealName()));
        userQuery.setCity(normalize(query.getCity()));
        userQuery.setCounty(normalize(query.getCounty()));
        userQuery.setSchoolName(normalize(query.getSchoolName()));
        userQuery.setAfterId(0L);
        userQuery.setLimit(MAX_FILTERED_USER_COUNT + 1);
        return authUserClient.listIdsByCondition(userQuery).orThrow();
    }

    private UnsubmittedPageResult filteredPage(
            Integer questionnaireId, List<Long> shouldAnswerIds, long requestedOffset, int pageSize) {
        Set<Long> submittedIds = submittedUserIds(questionnaireId, shouldAnswerIds);
        List<UnsubmittedAssignment> all = shouldAnswerIds.stream()
                .filter(userId -> !submittedIds.contains(userId))
                .map(userId -> new UnsubmittedAssignment(questionnaireId, userId))
                .toList();
        int from = (int) Math.min(all.size(), requestedOffset);
        int to = Math.min(all.size(), from + pageSize);
        return new UnsubmittedPageResult(all.size(), List.copyOf(all.subList(from, to)), false);
    }

    private UnsubmittedIndexMeta loadUnsubmittedIndexMeta(
            Integer questionnaireId, String scope) {
        try {
            String json = redis.opsForValue().get(indexKey(questionnaireId, scope, "meta"));
            return json == null ? null : objectMapper.readValue(json, UnsubmittedIndexMeta.class);
        } catch (Exception e) {
            log.warn("[未答卷索引] 读取索引元数据失败 questionnaireId={} scope={}",
                    questionnaireId, scope, e);
            return null;
        }
    }

    private void startUnsubmittedIndexBuild(
            UnsubmittedPageRequestDTO query, Integer questionnaireId,
            String scope, String lockKey) {
        Boolean locked = null;
        try {
            locked = redis.opsForValue().setIfAbsent(lockKey, "1", Duration.ofMinutes(30));
            if (!Boolean.TRUE.equals(locked)) {
                return;
            }
            writeUnsubmittedIndexMeta(
                    questionnaireId, scope, new UnsubmittedIndexMeta(
                            "BUILDING", 0, 0, null,
                            currentUnsubmittedVersion(questionnaireId),
                            System.currentTimeMillis()));
            unsubmittedIndexExecutor.execute(
                    () -> buildUnsubmittedIndex(query, questionnaireId, scope, lockKey));
        } catch (RuntimeException e) {
            log.warn("[未答卷索引] 启动后台构建失败 questionnaireId={} scope={}",
                    questionnaireId, scope, e);
            if (Boolean.TRUE.equals(locked)) {
                redis.delete(lockKey);
            }
        }
    }

    private void buildUnsubmittedIndex(
            UnsubmittedPageRequestDTO query, Integer questionnaireId,
            String scope, String lockKey) {
        String version = UUID.randomUUID().toString().replace("-", "");
        long answerVersion = currentUnsubmittedVersion(questionnaireId);
        List<Long> buffer = new ArrayList<>(UNSUBMITTED_INDEX_CHUNK_SIZE);
        long[] total = {0};
        int[] chunks = {0};
        long[] lastMetaUpdate = {System.currentTimeMillis()};
        try {
            forEachUnsubmittedAssignment(query, assignment -> {
                buffer.add(assignment.userId());
                total[0]++;
                if (buffer.size() == UNSUBMITTED_INDEX_CHUNK_SIZE) {
                    writeUnsubmittedChunk(
                            questionnaireId, scope, version, chunks[0]++, buffer);
                }
                long now = System.currentTimeMillis();
                if (now - lastMetaUpdate[0] >= Duration.ofSeconds(30).toMillis()) {
                    writeUnsubmittedIndexMeta(questionnaireId, scope,
                            new UnsubmittedIndexMeta(
                                    "BUILDING", total[0], chunks[0], version,
                                    answerVersion, now));
                    lastMetaUpdate[0] = now;
                }
            });
            if (!buffer.isEmpty()) {
                writeUnsubmittedChunk(
                        questionnaireId, scope, version, chunks[0]++, buffer);
            }
            writeUnsubmittedIndexMeta(questionnaireId, scope,
                    new UnsubmittedIndexMeta(
                            "READY", total[0], chunks[0], version,
                            answerVersion, System.currentTimeMillis()));
            log.info("[未答卷索引] 构建完成 questionnaireId={} scope={} total={} chunks={}",
                    questionnaireId, scope, total[0], chunks[0]);
        } catch (Exception e) {
            log.warn("[未答卷索引] 构建失败 questionnaireId={} scope={}",
                    questionnaireId, scope, e);
            try {
                redis.delete(indexKey(questionnaireId, scope, "meta"));
            } catch (RuntimeException ignored) {
                // 下次请求重新尝试构建。
            }
        } finally {
            try {
                redis.delete(lockKey);
            } catch (RuntimeException ignored) {
                // 构建锁由 TTL 自愈。
            }
        }
    }

    private void writeUnsubmittedChunk(
            Integer questionnaireId, String scope,
            String version, int chunkNo, List<Long> buffer) {
        try {
            String key = indexChunkKey(questionnaireId, scope, version, chunkNo);
            redis.opsForList().rightPush(key, objectMapper.writeValueAsString(buffer));
            redis.expire(key, UNSUBMITTED_INDEX_TTL);
            buffer.clear();
        } catch (Exception e) {
            throw new IllegalStateException("写入未答卷索引分片失败", e);
        }
    }

    private void writeUnsubmittedIndexMeta(
            Integer questionnaireId, String scope, UnsubmittedIndexMeta meta) {
        try {
            redis.opsForValue().set(indexKey(questionnaireId, scope, "meta"),
                    objectMapper.writeValueAsString(meta), UNSUBMITTED_INDEX_TTL);
        } catch (Exception e) {
            throw new IllegalStateException("写入未答卷索引元数据失败", e);
        }
    }

    private UnsubmittedPageResult readUnsubmittedIndexPage(
            Integer questionnaireId, String scope, UnsubmittedIndexMeta meta,
            long requestedOffset, int pageSize) {
        try {
            if (meta.answerVersion() != currentUnsubmittedVersion(questionnaireId)) {
                redis.delete(indexKey(questionnaireId, scope, "meta"));
                return new UnsubmittedPageResult(meta.total(), List.of(), true);
            }
            List<UnsubmittedAssignment> pageItems = new ArrayList<>(pageSize);
            long cursor = requestedOffset;
            while (cursor < meta.total() && pageItems.size() < pageSize) {
                int chunkNo = (int) (cursor / UNSUBMITTED_INDEX_CHUNK_SIZE);
                int from = (int) (cursor % UNSUBMITTED_INDEX_CHUNK_SIZE);
                List<String> chunkJson = redis.opsForList().range(
                        indexChunkKey(questionnaireId, scope, meta.version(), chunkNo), 0, 0);
                if (chunkJson == null || chunkJson.isEmpty()) {
                    throw new IllegalStateException("未答卷索引分片缺失");
                }
                List<Long> userIds = objectMapper.readValue(
                        chunkJson.getFirst(), new TypeReference<List<Long>>() {});
                int to = Math.min(userIds.size(), from + pageSize - pageItems.size());
                for (Long userId : userIds.subList(from, to)) {
                    pageItems.add(new UnsubmittedAssignment(questionnaireId, userId));
                }
                cursor += to - from;
            }
            return new UnsubmittedPageResult(meta.total(), pageItems, false);
        } catch (Exception e) {
            log.warn("[未答卷索引] 读取分页失败，转为后台重建 questionnaireId={} scope={}",
                    questionnaireId, scope, e);
            try {
                redis.delete(indexKey(questionnaireId, scope, "meta"));
            } catch (RuntimeException ignored) {
                // 下次请求重新构建。
            }
            return new UnsubmittedPageResult(meta.total(), List.of(), true);
        }
    }

    private String indexBuildLockKey(Integer questionnaireId, String scope) {
        return indexKey(questionnaireId, scope, "build-lock");
    }

    private String indexKey(Integer questionnaireId, String scope, String suffix) {
        String scopedSuffix = ALL_PROFILE_SCOPE.equals(scope)
                ? suffix : scope + ":" + suffix;
        return String.format(UNSUBMITTED_INDEX_KEY_FORMAT, questionnaireId, scopedSuffix);
    }

    private String indexChunkKey(
            Integer questionnaireId, String scope, String version, int chunkNo) {
        return indexKey(questionnaireId, scope,
                "chunk:" + version + ":" + chunkNo);
    }

    private long currentUnsubmittedVersion(Integer questionnaireId) {
        try {
            String value = redis.opsForValue().get(
                    String.format(UNSUBMITTED_VERSION_KEY_FORMAT, questionnaireId));
            return value == null ? 0L : Long.parseLong(value);
        } catch (RuntimeException e) {
            log.warn("[未答卷索引] 读取答卷版本失败 questionnaireId={}", questionnaireId, e);
            return 0L;
        }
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

    private boolean hasProfileFilter(UnsubmittedPageRequestDTO query) {
        return StringUtils.hasText(query.getRealName())
                || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty())
                || StringUtils.hasText(query.getSchoolName());
    }

    private String filterScope(UnsubmittedPageRequestDTO query) {
        String canonical = String.join("\u0000",
                Objects.toString(normalize(query.getRealName()), ""),
                Objects.toString(normalize(query.getCity()), ""),
                Objects.toString(normalize(query.getCounty()), ""),
                Objects.toString(normalize(query.getSchoolName()), ""));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return "filter-" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前 JDK 不支持 SHA-256", e);
        }
    }

    private String normalize(String value) {
        return StringUtils.trimWhitespace(value);
    }

    /** 问卷与用户组合的唯一键。 */
    public record UnsubmittedAssignment(Integer questionnaireId, Long userId) {
    }

    /** 当前页记录 + 精确未答卷总数。 */
    public record UnsubmittedPageResult(
            long total, List<UnsubmittedAssignment> assignments, boolean indexing) {
    }

    private record UnsubmittedIndexMeta(
            String status, long total, int chunks, String version,
            long answerVersion, long updatedAt) {
    }
}
