package com.guizhou.survey.exam.service.impl;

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
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.service.AdminAnswerExportService;
import com.guizhou.survey.exam.service.AnswerCsvRenderer;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 管理端导出：数据库分批读取，跨服务用户摘要也按批补齐。 */
@Service
@RequiredArgsConstructor
public class AdminAnswerExportServiceImpl implements AdminAnswerExportService {
    private static final int ANSWER_BATCH_SIZE = 500;
    private static final int USER_BATCH_SIZE = 1000;

    private final AnswerMapper answerMapper;
    private final AuthUserClient authUserClient;
    private final QuestionClient questionClient;
    private final AnswerCsvRenderer csvRenderer;

    @Override
    public void exportSubmitted(AnswerPageRequestDTO query, Writer writer) throws IOException {
        requireAdmin();
        List<Long> matchedUserIds = matchedUserIds(query);
        if (matchedUserIds != null && matchedUserIds.isEmpty()) {
            csvRenderer.writeSubmittedHeader(writer);
            writer.flush();
            return;
        }

        csvRenderer.writeSubmittedHeader(writer);
        Map<Integer, QuestionnairePaperDTO> papers = new HashMap<>();
        int pageNumber = 1;
        while (true) {
            Page<Answer> page = answerMapper.selectPage(
                    new Page<>(pageNumber, ANSWER_BATCH_SIZE, false),
                    submittedWrapper(query, matchedUserIds));
            List<Answer> records = page.getRecords();
            if (records == null || records.isEmpty()) {
                break;
            }

            List<Long> userIds = records.stream().map(Answer::getUserId).distinct().toList();
            Map<Long, UserBriefVO> users = usersByIds(userIds);
            for (Answer answer : records) {
                QuestionnairePaperDTO paper = papers.computeIfAbsent(
                        answer.getQuestionnaireId(), id -> questionClient.paper(id).orThrow());
                csvRenderer.writeSubmittedRow(writer, answer, users.get(answer.getUserId()), paper);
            }
            writer.flush();
            if (records.size() < ANSWER_BATCH_SIZE) {
                break;
            }
            pageNumber++;
        }
    }

    @Override
    public void exportUnsubmitted(UnsubmittedPageRequestDTO query, Writer writer) throws IOException {
        requireAdmin();
        ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
        userQuery.setQuestionnaireId(query.getQuestionnaireId());
        userQuery.setCity(StringUtils.trimWhitespace(query.getCity()));
        userQuery.setCounty(StringUtils.trimWhitespace(query.getCounty()));
        userQuery.setRealName(StringUtils.trimWhitespace(query.getRealName()));

        List<Long> shouldAnswerIds = authUserClient.listIdsByCondition(userQuery).orThrow();
        Set<Long> submittedIds = findSubmittedUserIds(query.getQuestionnaireId(), shouldAnswerIds);
        List<Long> unsubmittedIds = shouldAnswerIds.stream()
                .filter(id -> !submittedIds.contains(id))
                .sorted()
                .toList();

        csvRenderer.writeUnsubmittedHeader(writer);
        for (int from = 0; from < unsubmittedIds.size(); from += USER_BATCH_SIZE) {
            List<Long> batch = unsubmittedIds.subList(from,
                    Math.min(from + USER_BATCH_SIZE, unsubmittedIds.size()));
            Map<Long, UserBriefVO> users = usersByIds(batch);
            for (Long userId : batch) {
                csvRenderer.writeUnsubmittedRow(writer, userId, users.get(userId));
            }
            writer.flush();
        }
    }

    private void requireAdmin() {
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可导出答卷数据");
        }
    }

    private List<Long> matchedUserIds(AnswerPageRequestDTO query) {
        if (!StringUtils.hasText(query.getRealName()) && !StringUtils.hasText(query.getCity())
                && !StringUtils.hasText(query.getCounty())) {
            return null;
        }
        ExamUserIdQueryDTO userQuery = new ExamUserIdQueryDTO();
        userQuery.setRealName(StringUtils.trimWhitespace(query.getRealName()));
        userQuery.setCity(StringUtils.trimWhitespace(query.getCity()));
        userQuery.setCounty(StringUtils.trimWhitespace(query.getCounty()));
        return authUserClient.listIdsByCondition(userQuery).orThrow();
    }

    private LambdaQueryWrapper<Answer> submittedWrapper(AnswerPageRequestDTO query, List<Long> matchedUserIds) {
        return new LambdaQueryWrapper<Answer>()
                .select(Answer::getId, Answer::getUserId, Answer::getQuestionnaireId,
                        Answer::getAnswers, Answer::getCreateTime)
                .eq(query.getUserId() != null, Answer::getUserId, query.getUserId())
                .eq(query.getQuestionnaireId() != null, Answer::getQuestionnaireId, query.getQuestionnaireId())
                .in(matchedUserIds != null, Answer::getUserId, matchedUserIds)
                .orderByDesc(Answer::getCreateTime, Answer::getId);
    }

    private Set<Long> findSubmittedUserIds(Integer questionnaireId, List<Long> shouldAnswerIds) {
        Set<Long> submittedIds = new HashSet<>();
        for (int from = 0; from < shouldAnswerIds.size(); from += USER_BATCH_SIZE) {
            List<Long> batch = shouldAnswerIds.subList(
                    from, Math.min(from + USER_BATCH_SIZE, shouldAnswerIds.size()));
            answerMapper.selectList(new LambdaQueryWrapper<Answer>()
                            .select(Answer::getUserId)
                            .eq(Answer::getQuestionnaireId, questionnaireId)
                            .in(Answer::getUserId, batch))
                    .stream()
                    .map(Answer::getUserId)
                    .forEach(submittedIds::add);
        }
        return submittedIds;
    }

    private Map<Long, UserBriefVO> usersByIds(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        List<UserBriefVO> users = authUserClient.listByIds(new ArrayList<>(userIds)).orThrow();
        return users.stream().collect(Collectors.toMap(UserBriefVO::getId, Function.identity()));
    }
}
