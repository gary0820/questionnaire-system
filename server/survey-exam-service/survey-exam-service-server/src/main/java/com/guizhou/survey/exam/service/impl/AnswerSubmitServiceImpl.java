package com.guizhou.survey.exam.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerSubmitRequestDTO;
import com.guizhou.survey.exam.mq.AnswerSubmitMessage;
import com.guizhou.survey.exam.mq.AnswerSubmitProducer;
import com.guizhou.survey.exam.service.AnswerSubmitService;
import com.guizhou.survey.exam.support.AnswerSubmissionValidator;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 每次用户主动交卷意图都投递一条消息；同一 submissionId 的故障重投由消费端幂等。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnswerSubmitServiceImpl implements AnswerSubmitService {
    private final QuestionClient questionClient;
    private final AnswerSubmissionValidator validator;
    private final AnswerSubmitProducer producer;
    private final ObjectMapper objectMapper;

    @Override
    public void submit(AnswerSubmitRequestDTO request) {
        LoginUser user = UserContext.require();
        if (!Roles.EXAMINEE.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅答卷账号可以提交答卷");
        }
        if (user.getQuestionnaireId() == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "请先选择问卷");
        }

        QuestionnairePaperDTO paper;
        try {
            paper = questionClient.questions(user.getQuestionnaireId()).orThrow();
        } catch (BizException exception) {
            throw exception;
        } catch (Exception exception) {
            log.warn("交卷读取已发布题库失败 questionnaireId={}：{}",
                    user.getQuestionnaireId(), exception.getMessage());
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "题库服务暂不可用，请稍后重试");
        }
        validator.validate(paper, request.getAnswers());

        AnswerSubmitMessage message = new AnswerSubmitMessage(request.getSubmissionId(), user.getUserId(),
                user.getQuestionnaireId(), objectMapper.valueToTree(request.getAnswers()).toString());
        producer.send(message);
    }
}
