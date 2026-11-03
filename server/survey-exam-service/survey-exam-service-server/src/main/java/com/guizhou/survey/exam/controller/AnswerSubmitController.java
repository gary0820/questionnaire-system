package com.guizhou.survey.exam.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerSubmitRequestDTO;
import com.guizhou.survey.exam.mq.AnswerSubmitMessage;
import com.guizhou.survey.exam.mq.AnswerSubmitProducer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 答卷者交卷接口：校验通过即投递 MQ 并返回"已受理"，落库由 Consumer 异步完成。
 * <p>路径不带 /api/exam 前缀：网关按 exam 路由 StripPrefix=2 转发，外部路径仍是 /api/exam/**。
 */
@RestController
@RequestMapping("/answer")
@RequiredArgsConstructor
@Tag(name = "交卷", description = "答卷者提交整卷答案，投递 MQ 异步落库")
public class AnswerSubmitController {

    private final AnswerSubmitProducer answerSubmitProducer;
    private final ObjectMapper objectMapper;

    /**
     * 提交整卷答案。问卷取登录时选定的那套卷；接口立即返回，不保证落库完成。
     *
     * @param request 整卷答案
     * @return 统一包装的空结果
     */
    @PostMapping("/submit")
    @Operation(summary = "提交答卷",
            description = "仅答卷者且必须先选卷；提交即受理，答案经 MQ 异步落库")
    public Result<Void> submit(@Valid @RequestBody AnswerSubmitRequestDTO request) {
        LoginUser user = UserContext.require();
        if (!Roles.EXAMINEE.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅答卷账号可以提交答卷");
        }
        if (user.getQuestionnaireId() == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "请先选择问卷");
        }
        AnswerSubmitMessage message = new AnswerSubmitMessage(user.getUserId(), user.getQuestionnaireId(),
                objectMapper.valueToTree(request.getAnswers()).toString());
        answerSubmitProducer.send(message);
        return Result.ok();
    }
}
