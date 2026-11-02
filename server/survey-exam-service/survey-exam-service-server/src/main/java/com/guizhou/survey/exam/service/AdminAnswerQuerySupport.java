package com.guizhou.survey.exam.service;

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
import java.util.stream.Collectors;

/** 管理端答卷筛选与未答卷差集，分页和导出共用，禁止两套口径漂移。 */
@Component
@RequiredArgsConstructor
public class AdminAnswerQuerySupport {
    private static final int USER_BATCH_SIZE = 1000;

    private final AnswerMapper answerMapper;
    private final AuthUserClient authUserClient;
    private final QuestionClient questionClient;

    /**
     * 解析已答卷查询中的用户条件。返回 null 表示不限制用户，空列表表示确定无命中。
     */
    public List<Long> matchedSubmittedUserIds(AnswerPageRequestDTO query) {
        boolean hasProfileFilter = StringUtils.hasText(query.getRealName())
                || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty());
        boolean hasSchoolFilter = StringUtils.hasText(query.getSchoolName());
        if (!hasProfileFilter && !hasSchoolFilter) {
            return null;
        }

        List<Long> candidates = null;
        if (hasProfileFilter) {
            ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
            userQuery.setRealName(normalize(query.getRealName()));
            userQuery.setCity(normalize(query.getCity()));
            userQuery.setCounty(normalize(query.getCounty()));
            candidates = authUserClient.listIdsByCondition(userQuery).orThrow();
            if (candidates.isEmpty()) {
                return List.of();
            }
        }
        if (!hasSchoolFilter) {
            return candidates;
        }
        if (candidates == null) {
            candidates = answerUserIds(query.getQuestionnaireId(), query.getUserId());
        }
        return filterBySchool(candidates, query.getSchoolName());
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
                            && user.getSchoolName().toLowerCase(Locale.ROOT).contains(keyword);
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
}
