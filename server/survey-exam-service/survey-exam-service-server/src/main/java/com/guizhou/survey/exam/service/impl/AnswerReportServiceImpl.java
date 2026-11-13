package com.guizhou.survey.exam.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.exam.api.dto.AnswerStatQueryDTO;
import com.guizhou.survey.exam.api.dto.AnswerTrendQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerCityCountVO;
import com.guizhou.survey.exam.api.vo.AnswerCountyCountVO;
import com.guizhou.survey.exam.api.vo.AnswerParticipantsVO;
import com.guizhou.survey.exam.api.vo.AnswerTrendVO;
import com.guizhou.survey.exam.mapper.AnswerReportMapper;
import com.guizhou.survey.exam.mapper.model.AnswerParticipantAggregate;
import com.guizhou.survey.exam.mapper.model.AnswerTrendPoint;
import com.guizhou.survey.exam.service.AnswerReportService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/** exam 侧报表聚合：只返回原始计数，不计算百分比。 */
@Service
@Slf4j
public class AnswerReportServiceImpl implements AnswerReportService {
    private static final int USER_BATCH_SIZE = 1000;
    private static final int USER_PAGE_SIZE = 5000;
    private static final int PROFILE_USER_PAGE_SIZE = 20_000;
    private static final int PROFILE_AGGREGATION_PARALLELISM = 8;
    private static final Duration PROFILE_CACHE_TTL = Duration.ofMinutes(5);
    /** 缓存键追加名单/答卷版本，避免名单变化后旧分子与新分母混用。 */
    private static final String PROFILE_CACHE_PREFIX =
            "survey:exam:report:eligible-profile-counts:v2:";

    private final AnswerReportMapper answerReportMapper;
    private final AuthUserClient authUserClient;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final TaskExecutor reportAggregationExecutor;

    public AnswerReportServiceImpl(
            AnswerReportMapper answerReportMapper,
            AuthUserClient authUserClient,
            StringRedisTemplate redis,
            ObjectMapper objectMapper,
            @Qualifier("reportAggregationExecutor") TaskExecutor reportAggregationExecutor) {
        this.answerReportMapper = answerReportMapper;
        this.authUserClient = authUserClient;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.reportAggregationExecutor = reportAggregationExecutor;
    }

    @Override
    public AnswerParticipantsVO participants(AnswerStatQueryDTO query) {
        requireQuestionnaireId(query.getQuestionnaireId());
        long submittedRows = 0;
        long submittedPeople = 0;
        long repeatPeople = 0;
        LocalDateTime firstSubmitTime = null;
        LocalDateTime lastSubmitTime = null;

        boolean hasAreaFilter = StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty());
        if (!hasAreaFilter) {
            AnswerParticipantAggregate aggregate = answerReportMapper.selectQuestionnaireAggregate(
                    query.getQuestionnaireId());
            submittedRows = longValue(aggregate.getSubmittedRows());
            submittedPeople = longValue(aggregate.getSubmittedPeople());
            repeatPeople = longValue(aggregate.getRepeatPeople());
            firstSubmitTime = aggregate.getFirstSubmitTime();
            lastSubmitTime = aggregate.getLastSubmitTime();
        } else {
            /*
             * 地区可能命中几十万甚至上百万用户。这里用 afterId 分批拉取，
             * 每页最多 5000 个 ID，再按 1000 个用户做答题聚合；本页处理完即释放。
             * 不能再用一次全量接口把整个地区放进 JVM。
             */
            Long afterId = null;
            boolean hasAnyUser = false;
            while (true) {
                ExamUserIdQueryDTO userQuery = newAreaQuery(
                        query.getCity(), query.getCounty(), afterId);
                List<Long> page = authUserClient.listIdsByCondition(userQuery).orThrow();
                if (page.isEmpty()) {
                    break;
                }
                hasAnyUser = true;
                for (int from = 0; from < page.size(); from += USER_BATCH_SIZE) {
                    List<Long> batch = page.subList(
                            from, Math.min(from + USER_BATCH_SIZE, page.size()));
                    AnswerParticipantAggregate aggregate = answerReportMapper.selectParticipants(
                            query.getQuestionnaireId(), batch);
                    submittedRows += longValue(aggregate.getSubmittedRows());
                    submittedPeople += longValue(aggregate.getSubmittedPeople());
                    repeatPeople += longValue(aggregate.getRepeatPeople());
                    firstSubmitTime = earlier(firstSubmitTime, aggregate.getFirstSubmitTime());
                    lastSubmitTime = later(lastSubmitTime, aggregate.getLastSubmitTime());
                }
                afterId = page.get(page.size() - 1);
                if (page.size() < USER_PAGE_SIZE) {
                    break;
                }
            }
            if (!hasAnyUser) {
                return emptyParticipants();
            }
        }

        AnswerParticipantsVO result = new AnswerParticipantsVO();
        result.setSubmittedRows(toInt(submittedRows));
        result.setSubmittedPeople(toInt(submittedPeople));
        result.setRepeatPeople(toInt(repeatPeople));
        result.setFirstSubmitTime(firstSubmitTime);
        result.setLastSubmitTime(lastSubmitTime);
        return result;
    }

    @Override
    public List<AnswerCityCountVO> countByCity(Integer questionnaireId) {
        requireQuestionnaireId(questionnaireId);
        SubmittedProfileCounts profiles = countSubmittedProfiles(questionnaireId);
        Map<String, Integer> counts = new TreeMap<>(Comparator.nullsFirst(String::compareTo));
        counts.putAll(profiles.cityCounts());
        if (profiles.missingProfiles() > 0) {
            counts.merge(null, toInt(profiles.missingProfiles()), Integer::sum);
        }

        return counts.entrySet().stream()
                .map(entry -> new AnswerCityCountVO(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    public List<AnswerTrendVO> trend(AnswerTrendQueryDTO query) {
        requireQuestionnaireId(query.getQuestionnaireId());
        String bucket = StringUtils.hasText(query.getBucket())
                ? query.getBucket().trim().toLowerCase(Locale.ROOT) : "hour";
        if (!"hour".equals(bucket) && !"day".equals(bucket)) {
            throw new BizException(ResultCode.BIZ_ERROR, "趋势粒度只支持 hour 或 day");
        }

        LocalDateTime from = parseTime(query.getFrom(), "from");
        LocalDateTime to = parseTime(query.getTo(), "to");
        // ⚠️ 不给 to 兜"当前时间"：create_time 由数据库服务器写入，而"现在"取的是应用服务器时钟。
        // 两台机器只要差几十秒，latest_time <= to 就会把刚落库的记录当成未来数据滤掉 ——
        // 现象是交了卷、participants/count-by-city 都有人数，趋势图却要等一两分钟才出柱子。
        // 不传 to 表示不限上界，数据本来也不可能真在未来。
        if (from != null && to != null && from.isAfter(to)) {
            throw new BizException(ResultCode.BIZ_ERROR, "from 不能晚于 to");
        }

        List<AnswerTrendPoint> points = "day".equals(bucket)
                ? answerReportMapper.selectTrendByDay(query.getQuestionnaireId(), from, to)
                : answerReportMapper.selectTrendByHour(query.getQuestionnaireId(), from, to);
        return points.stream()
                .map(point -> new AnswerTrendVO(point.getBucket(), toInt(longValue(point.getCount()))))
                .toList();
    }

    @Override
    public List<AnswerCountyCountVO> countByCounty(Integer questionnaireId) {
        requireQuestionnaireId(questionnaireId);
        SubmittedProfileCounts profiles = countSubmittedProfiles(questionnaireId);
        Map<CityCounty, Integer> counts = new TreeMap<>(
                Comparator.comparing(CityCounty::city, Comparator.nullsFirst(String::compareTo))
                        .thenComparing(CityCounty::county, Comparator.nullsFirst(String::compareTo)));
        counts.putAll(profiles.countyCounts());
        if (profiles.missingProfiles() > 0) {
            counts.merge(new CityCounty(null, null), toInt(profiles.missingProfiles()), Integer::sum);
        }

        return counts.entrySet().stream()
                .map(entry -> new AnswerCountyCountVO(
                        entry.getKey().city(), entry.getKey().county(), entry.getValue()))
                .toList();
    }

    private ExamUserIdQueryDTO newAreaQuery(String city, String county, Long afterId) {
        ExamUserIdQueryDTO query = new ExamUserIdQueryDTO();
        query.setCity(normalize(city));
        query.setCounty(normalize(county));
        query.setAfterId(afterId);
        query.setLimit(USER_PAGE_SIZE);
        return query;
    }

    /**
     * 按用户 ID 游标分页读取已答卷用户，并增量累计城市/区县人数。
     * 每页 5000 个 ID 交给 auth 聚合成少量地区行，最多 8 页并发处理；
     * 城市和区县接口共用 5 分钟缓存。
     */
    private SubmittedProfileCounts countSubmittedProfiles(Integer questionnaireId) {
        // 读取和写入必须使用同一个版本键：计算过程中若名单/答卷版本推进，
        // 本次结果只会写回旧版本键，后续请求会因版本不匹配而重新计算，不会污染新缓存。
        String cacheKey = profileCacheKey(questionnaireId);
        SubmittedProfileCounts cached = readProfileCache(cacheKey);
        if (cached != null) {
            return cached;
        }

        Map<CityCounty, Long> regionCounts = new HashMap<>();
        long totalPeople = 0;
        Long afterId = 0L;
        List<CompletableFuture<List<UserRegionCountVO>>> futures =
                new ArrayList<>(PROFILE_AGGREGATION_PARALLELISM);
        while (true) {
            List<Long> page = answerReportMapper.selectSubmittedUserIdsPage(
                    questionnaireId, afterId, PROFILE_USER_PAGE_SIZE);
            if (page.isEmpty()) {
                break;
            }
            totalPeople += page.size();
            List<Long> immutablePage = List.copyOf(page);
            futures.add(CompletableFuture.supplyAsync(
                    () -> authUserClient.countRegionsByIds(immutablePage).orThrow(),
                    reportAggregationExecutor));
            if (futures.size() == PROFILE_AGGREGATION_PARALLELISM) {
                mergeRegionCounts(futures, regionCounts);
                futures.clear();
            }
            afterId = page.get(page.size() - 1);
            if (page.size() < PROFILE_USER_PAGE_SIZE) {
                break;
            }
        }
        mergeRegionCounts(futures, regionCounts);

        SubmittedProfileCounts result = toProfileCounts(totalPeople, regionCounts);
        writeProfileCache(cacheKey, result);
        return result;
    }

    private void mergeRegionCounts(
            List<CompletableFuture<List<UserRegionCountVO>>> futures,
            Map<CityCounty, Long> regionCounts) {
        for (CompletableFuture<List<UserRegionCountVO>> future : futures) {
            for (UserRegionCountVO region : future.join()) {
                regionCounts.merge(
                        new CityCounty(region.getCity(), region.getCounty()),
                        longValue(region.getCount()), Long::sum);
            }
        }
    }

    private SubmittedProfileCounts toProfileCounts(
            long totalPeople, Map<CityCounty, Long> regionCounts) {
        Map<String, Integer> cityCounts = new HashMap<>();
        Map<CityCounty, Integer> countyCounts = new HashMap<>();
        long matchedPeople = 0;
        for (Map.Entry<CityCounty, Long> entry : regionCounts.entrySet()) {
            int count = toInt(entry.getValue());
            matchedPeople += count;
            cityCounts.merge(entry.getKey().city(), count, Integer::sum);
            countyCounts.merge(entry.getKey(), count, Integer::sum);
        }
        return new SubmittedProfileCounts(
                cityCounts, countyCounts, Math.max(0, totalPeople - matchedPeople));
    }

    /**
     * 地区分布缓存的版本键。
     *
     * <p>应填人数缓存会在名单/角色映射写入后立即失效，但已提交地区分布此前只按问卷 ID 缓存。
     * 两边失效时机不一致时，会出现“已提交”来自旧名单、“应填”来自新名单，完成率超过 100%。
     * 这里复用学校汇总的名单版本和答卷版本，让分子缓存随同一套数据代次一起切换。
     *
     * @return null 表示版本读取失败，本次跳过缓存，直接查库
     */
    private String profileCacheKey(Integer questionnaireId) {
        try {
            String rosterVersion = redis.opsForValue().get(RedisKeys.SCOPED_SUMMARY_GLOBAL_VERSION);
            String answerVersion = redis.opsForValue().get(
                    RedisKeys.scopedSummaryAnswerVersion(questionnaireId));
            return PROFILE_CACHE_PREFIX
                    + (rosterVersion == null ? "0" : rosterVersion) + ":"
                    + (answerVersion == null ? "0" : answerVersion) + ":"
                    + questionnaireId;
        } catch (Exception exception) {
            log.warn("[地区报表] 读取缓存版本失败，本次跳过缓存 questionnaireId={}",
                    questionnaireId, exception);
            return null;
        }
    }

    private SubmittedProfileCounts readProfileCache(String cacheKey) {
        if (cacheKey == null) {
            return null;
        }
        try {
            String json = redis.opsForValue().get(cacheKey);
            if (json == null) {
                return null;
            }
            CachedProfileCounts cached = objectMapper.readValue(
                    json, new TypeReference<CachedProfileCounts>() {});
            Map<CityCounty, Long> regionCounts = new HashMap<>();
            for (UserRegionCountVO region : cached.regionCounts()) {
                regionCounts.merge(
                        new CityCounty(region.getCity(), region.getCounty()),
                        longValue(region.getCount()), Long::sum);
            }
            return toProfileCounts(cached.totalPeople(), regionCounts);
        } catch (Exception exception) {
            log.warn("[地区报表] 读取缓存失败 key={}", cacheKey, exception);
            return null;
        }
    }

    private void writeProfileCache(String cacheKey, SubmittedProfileCounts counts) {
        if (cacheKey == null) {
            return;
        }
        try {
            long totalPeople = counts.cityCounts().values().stream()
                    .mapToLong(Integer::longValue)
                    .sum() + counts.missingProfiles();
            List<UserRegionCountVO> regions = counts.countyCounts().entrySet().stream()
                    .map(entry -> new UserRegionCountVO(
                            entry.getKey().city(), entry.getKey().county(),
                            entry.getValue().longValue()))
                    .toList();
            String json = objectMapper.writeValueAsString(
                    new CachedProfileCounts(totalPeople, regions));
            redis.opsForValue().set(cacheKey, json, PROFILE_CACHE_TTL);
        } catch (Exception exception) {
            log.warn("[地区报表] 写入缓存失败 key={}", cacheKey, exception);
        }
    }

    private LocalDateTime parseTime(String raw, String fieldName) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String value = raw.trim();
        try {
            if (value.length() == 10) {
                return LocalDate.parse(value).atStartOfDay();
            }
            if (value.indexOf(' ') > 0) {
                value = value.replace(' ', 'T');
            }
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException exception) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    fieldName + " 时间格式应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    private AnswerParticipantsVO emptyParticipants() {
        AnswerParticipantsVO result = new AnswerParticipantsVO();
        result.setSubmittedRows(0);
        result.setSubmittedPeople(0);
        result.setRepeatPeople(0);
        return result;
    }

    private void requireQuestionnaireId(Integer questionnaireId) {
        if (questionnaireId == null || questionnaireId <= 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "问卷 ID 必须为正整数");
        }
    }

    private String normalize(String value) {
        return StringUtils.trimWhitespace(value);
    }

    private long longValue(Long value) {
        return value == null ? 0 : value;
    }

    private int toInt(long value) {
        if (value > Integer.MAX_VALUE) {
            throw new BizException(ResultCode.SERVER_ERROR, "统计结果超出整型范围");
        }
        return (int) value;
    }

    private LocalDateTime earlier(LocalDateTime left, LocalDateTime right) {
        if (left == null) {
            return right;
        }
        if (right == null) {
            return left;
        }
        return left.isBefore(right) ? left : right;
    }

    private LocalDateTime later(LocalDateTime left, LocalDateTime right) {
        if (left == null) {
            return right;
        }
        if (right == null) {
            return left;
        }
        return left.isAfter(right) ? left : right;
    }

    private record CityCounty(String city, String county) {
    }

    private record CachedProfileCounts(
            long totalPeople, List<UserRegionCountVO> regionCounts) {
    }

    private record SubmittedProfileCounts(
            Map<String, Integer> cityCounts,
            Map<CityCounty, Integer> countyCounts,
            long missingProfiles) {
    }
}
