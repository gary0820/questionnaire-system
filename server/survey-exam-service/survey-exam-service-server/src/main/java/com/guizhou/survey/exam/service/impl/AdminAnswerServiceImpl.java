package com.guizhou.survey.exam.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.mapper.model.AnswerSubmitCountRow;
import com.guizhou.survey.exam.service.AdminAnswerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 姓名和地区先通过 auth 筛出用户 ID，再对答卷做数据库分页；分页后批量补用户摘要和提交序号。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminAnswerServiceImpl implements AdminAnswerService {

    private final AnswerMapper answerMapper;
    private final AuthUserClient authUserClient;
    private final ObjectMapper objectMapper;

    @Override
    public AnswerPageVO page(AnswerPageRequestDTO query) {
        // 网关允许答卷者进入 /api/exam/**，管理端查询必须在访问数据库前再校验角色。
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可查询答题记录");
        }

        List<Long> matchedUserIds = null;
        if (StringUtils.hasText(query.getRealName()) || StringUtils.hasText(query.getCity())
                || StringUtils.hasText(query.getCounty())) {
            ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
            userQuery.setRealName(StringUtils.hasText(query.getRealName()) ? query.getRealName().trim() : null);
            userQuery.setCity(StringUtils.hasText(query.getCity()) ? query.getCity().trim() : null);
            userQuery.setCounty(StringUtils.hasText(query.getCounty()) ? query.getCounty().trim() : null);
            matchedUserIds = authUserClient.listIdsByCondition(userQuery).orThrow();
            if (matchedUserIds == null || matchedUserIds.isEmpty()) {
                return new AnswerPageVO(0, List.of());
            }
        }

        LambdaQueryWrapper<Answer> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(Answer::getId, Answer::getUserId, Answer::getQuestionnaireId,
                        Answer::getAnswers, Answer::getCreateTime)
                .eq(query.getUserId() != null, Answer::getUserId, query.getUserId())
                .eq(query.getQuestionnaireId() != null, Answer::getQuestionnaireId, query.getQuestionnaireId())
                .in(matchedUserIds != null, Answer::getUserId, matchedUserIds)
                .orderByDesc(Answer::getCreateTime, Answer::getId);

        Page<Answer> page = answerMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        List<Answer> records = page.getRecords();
        if (records.isEmpty()) {
            return new AnswerPageVO(page.getTotal(), List.of());
        }

        List<Long> userIds = records.stream().map(Answer::getUserId).distinct().toList();
        List<UserBriefVO> userBriefs = authUserClient.listByIds(userIds).orThrow();
        Map<Long, UserBriefVO> userById = userBriefs == null ? Map.of() : userBriefs.stream()
                .collect(Collectors.toMap(UserBriefVO::getId, Function.identity(), (left, right) -> left));

        List<Long> answerIds = records.stream().map(Answer::getId).toList();
        Map<Long, Long> submitCountByAnswerId = answerMapper.selectSubmitCounts(answerIds).stream()
                .collect(Collectors.toMap(AnswerSubmitCountRow::getAnswerId,
                        AnswerSubmitCountRow::getSubmitCount));

        List<AnswerPageVO.Item> rows = records.stream()
                .map(answer -> toItem(answer, userById.get(answer.getUserId()),
                        submitCountByAnswerId.get(answer.getId())))
                .toList();
        return new AnswerPageVO(page.getTotal(), rows);
    }

    private AnswerPageVO.Item toItem(Answer answer, UserBriefVO user, Long submitCount) {
        AnswerPageVO.Item item = new AnswerPageVO.Item(
                answer.getId(), answer.getUserId(), answer.getQuestionnaireId(), answer.getCreateTime());
        if (user != null) {
            item.setAccount(user.getUsername());
            item.setName(user.getRealName());
            item.setSchoolName(user.getSchoolName());
            item.setRegionName(toRegionName(user.getCity(), user.getCounty()));
        }
        item.setSubmitCount(submitCount == null ? null : Math.toIntExact(submitCount));
        item.setAnsweredCount(countAnswered(answer.getId(), answer.getAnswers()));
        return item;
    }

    private String toRegionName(String city, String county) {
        boolean hasCity = StringUtils.hasText(city);
        boolean hasCounty = StringUtils.hasText(county);
        if (hasCity && hasCounty) {
            return city + " / " + county;
        }
        if (hasCity) {
            return city;
        }
        return hasCounty ? county : null;
    }

    private Integer countAnswered(Long answerId, String answers) {
        if (!StringUtils.hasText(answers)) {
            return 0;
        }
        try {
            JsonNode root = objectMapper.readTree(answers);
            if (!root.isArray()) {
                log.warn("答卷 answers 不是数组，无法统计已答题数。answerId={}", answerId);
                return null;
            }

            Set<Long> answeredQuestionIds = new HashSet<>();
            for (JsonNode answer : root) {
                JsonNode questionId = answer.get("questionId");
                JsonNode value = answer.get("value");
                if (questionId != null && questionId.canConvertToLong()
                        && questionId.longValue() > 0 && hasAnsweredValue(value)) {
                    answeredQuestionIds.add(questionId.longValue());
                }
            }
            return answeredQuestionIds.size();
        } catch (JsonProcessingException e) {
            log.warn("答卷 answers JSON 异常，无法统计已答题数。answerId={}", answerId);
            return null;
        }
    }

    private boolean hasAnsweredValue(JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return false;
        }
        if (value.isTextual()) {
            return StringUtils.hasText(value.textValue());
        }
        if (value.isArray() || value.isObject()) {
            for (JsonNode child : value) {
                if (hasAnsweredValue(child)) {
                    return true;
                }
            }
            return false;
        }
        return value.isNumber() || value.isBoolean();
    }
}
