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
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** 管理端答卷筛选与未答卷差集，分页和导出共用，禁止两套口径漂移。 */
@Component
@RequiredArgsConstructor
public class AdminAnswerQuerySupport {
    private static final int USER_BATCH_SIZE = 1000;
    private static final int USER_PAGE_SIZE = 5000;
    private static final int MAX_FILTERED_USER_COUNT = 5000;

    private final AnswerMapper answerMapper;
    private final AuthUserClient authUserClient;
    private final QuestionClient questionClient;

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
     * 生成“用户 × 问卷”的未答卷记录。所有问卷按 ID 升序，用户再按 ID 升序。
     */
    public List<UnsubmittedAssignment> unsubmittedAssignments(UnsubmittedPageRequestDTO query) {
        List<Integer> questionnaireIds = questionnaireIds(query);
        Map<Integer, List<Long>> shouldAnswerByQuestionnaire = new HashMap<>();
        Set<Long> candidateUserIds = new LinkedHashSet<>();
        boolean hasSchoolFilter = StringUtils.hasText(query.getSchoolName());

        for (Integer questionnaireId : questionnaireIds) {
            ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
            userQuery.setQuestionnaireId(questionnaireId);
            userQuery.setRealName(normalize(query.getRealName()));
            userQuery.setCity(normalize(query.getCity()));
            userQuery.setCounty(normalize(query.getCounty()));
            List<Long> shouldAnswerIds = authUserClient.listIdsByCondition(userQuery).orThrow();
            shouldAnswerByQuestionnaire.put(questionnaireId, shouldAnswerIds);
            if (hasSchoolFilter) {
                candidateUserIds.addAll(shouldAnswerIds);
            }
        }

        Set<Long> schoolMatchedIds = null;
        if (hasSchoolFilter) {
            schoolMatchedIds = new HashSet<>(filterBySchool(candidateUserIds, query.getSchoolName()));
        }

        List<UnsubmittedAssignment> assignments = new ArrayList<>();
        for (Integer questionnaireId : questionnaireIds) {
            List<Long> shouldAnswerIds = shouldAnswerByQuestionnaire.getOrDefault(questionnaireId, List.of());
            if (schoolMatchedIds != null) {
                Set<Long> matchedIds = schoolMatchedIds;
                shouldAnswerIds = shouldAnswerIds.stream().filter(matchedIds::contains).toList();
            }
            Set<Long> submittedIds = submittedUserIds(questionnaireId, shouldAnswerIds);
            for (Long userId : shouldAnswerIds) {
                if (!submittedIds.contains(userId)) {
                    assignments.add(new UnsubmittedAssignment(questionnaireId, userId));
                }
            }
        }
        return assignments.stream()
                .sorted(Comparator.comparing(UnsubmittedAssignment::questionnaireId)
                        .thenComparing(UnsubmittedAssignment::userId))
                .toList();
    }

    /**
     * 流式计算未答卷分页：扫描全部应签用户得到精确总数，但只保留当前页。
     * 这是管理端分页接口使用的路径，避免把数百万条 assignment 放入 JVM。
     */
    public UnsubmittedPageResult unsubmittedPage(UnsubmittedPageRequestDTO query) {
        int pageSize = query.getSize() == null || query.getSize() < 1
                ? 20 : Math.min(query.getSize(), 200);
        int pageNo = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        long offset = (long) (pageNo - 1) * pageSize;
        List<UnsubmittedAssignment> pageItems = new ArrayList<>(pageSize);
        long[] total = {0};
        forEachUnsubmittedAssignment(query, assignment -> {
            if (total[0] >= offset && pageItems.size() < pageSize) {
                pageItems.add(assignment);
            }
            total[0]++;
        });
        return new UnsubmittedPageResult(total[0], pageItems);
    }

    /**
     * 单次流式扫描全部未答卷组合；调用方负责按批消费，避免在内存构造完整差集。
     */
    public void forEachUnsubmittedAssignment(
            UnsubmittedPageRequestDTO query,
            Consumer<UnsubmittedAssignment> consumer) {
        List<Integer> questionnaireIds = questionnaireIds(query);
        boolean profileFiltered = StringUtils.hasText(query.getRealName())
                || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty())
                || StringUtils.hasText(query.getSchoolName());
        for (Integer questionnaireId : questionnaireIds) {
            Long afterId = null;
            long matchedUsers = 0;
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

                matchedUsers += userIds.size();
                if (profileFiltered && matchedUsers > MAX_FILTERED_USER_COUNT) {
                    throw new BizException(ResultCode.BIZ_ERROR,
                            "筛选命中超过5000人，请继续缩小姓名、地区或学校范围");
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

    private List<Long> answerUserIds(Integer questionnaireId, Long userId) {
        return answerMapper.selectList(new LambdaQueryWrapper<Answer>()
                        .select(Answer::getUserId)
                        .eq(questionnaireId != null, Answer::getQuestionnaireId, questionnaireId)
                        .eq(userId != null, Answer::getUserId, userId)
                        .groupBy(Answer::getUserId))
                .stream()
                .map(Answer::getUserId)
                .distinct()
                .toList();
    }

    private List<Long> filterBySchool(Collection<Long> candidateIds, String schoolName) {
        String keyword = normalize(schoolName).toLowerCase(Locale.ROOT);
        Map<Long, UserBriefVO> users = usersByIds(candidateIds);
        return candidateIds.stream()
                .distinct()
                .filter(userId -> {
                    UserBriefVO user = users.get(userId);
                    return user != null && user.getSchoolName() != null
                            && user.getSchoolName().toLowerCase(Locale.ROOT).startsWith(keyword);
                })
                .toList();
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
}
