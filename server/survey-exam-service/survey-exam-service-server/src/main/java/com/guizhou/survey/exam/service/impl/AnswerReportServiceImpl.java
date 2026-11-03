package com.guizhou.survey.exam.service.impl;

import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** exam 侧报表聚合：只返回原始计数，不计算百分比。 */
@Service
@RequiredArgsConstructor
public class AnswerReportServiceImpl implements AnswerReportService {
    private static final int USER_BATCH_SIZE = 1000;
    private static final int USER_PAGE_SIZE = 5000;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AnswerReportMapper answerReportMapper;
    private final AuthUserClient authUserClient;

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
            AnswerParticipantAggregate aggregate = answerReportMapper.selectQuestionnaireTimeSummary(
                    query.getQuestionnaireId());
            submittedRows = longValue(aggregate.getSubmittedRows());
            submittedPeople = answerReportMapper.selectSubmittedPeople(query.getQuestionnaireId());
            repeatPeople = answerReportMapper.selectRepeatPeople(query.getQuestionnaireId());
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
        if (to == null) {
            to = LocalDateTime.now(BUSINESS_ZONE);
        }
        if (from != null && from.isAfter(to)) {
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
     * 内存上限是当前 5000 个 ID、对应档案和少量地区聚合项。
     */
    private SubmittedProfileCounts countSubmittedProfiles(Integer questionnaireId) {
        Map<String, Integer> cityCounts = new HashMap<>();
        Map<CityCounty, Integer> countyCounts = new HashMap<>();
        long missingProfiles = 0;
        Long afterId = null;
        while (true) {
            List<Long> page = answerReportMapper.selectSubmittedUserIdsPage(
                    questionnaireId, afterId, USER_PAGE_SIZE);
            if (page.isEmpty()) {
                break;
            }
            Map<Long, UserBriefVO> users = authUserClient.listByIds(page).orThrow().stream()
                    .collect(Collectors.toMap(
                            UserBriefVO::getId, Function.identity(), (left, right) -> left));
            for (Long userId : page) {
                UserBriefVO user = users.get(userId);
                if (user == null) {
                    missingProfiles++;
                    continue;
                }
                cityCounts.merge(user.getCity(), 1, Integer::sum);
                countyCounts.merge(new CityCounty(user.getCity(), user.getCounty()), 1, Integer::sum);
            }
            afterId = page.get(page.size() - 1);
            if (page.size() < USER_PAGE_SIZE) {
                break;
            }
        }
        return new SubmittedProfileCounts(cityCounts, countyCounts, missingProfiles);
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

    private record SubmittedProfileCounts(
            Map<String, Integer> cityCounts,
            Map<CityCounty, Integer> countyCounts,
            long missingProfiles) {
    }
}
