package com.guizhou.survey.question.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.question.api.vo.QuestionPaperVO;
import com.guizhou.survey.question.service.QuestionnairePaperService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 学生端公开取题入口，必须经网关认证；不向浏览器暴露内部凭据或内部接口。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "学生端取题")
public class QuestionPaperController {
    private final QuestionnairePaperService paperService;

    /** 只读取可信会话中已选问卷，参数不能用于切换到其他问卷。 */
    @GetMapping("/api/question/paper")
    @Operation(summary = "学生读取已发布整卷", description = "仅答卷者；问卷ID必须与会话已选问卷一致")
    public Result<QuestionPaperVO> paper(@RequestParam("questionnaireId") @Positive Integer questionnaireId) {
        return Result.ok(paperService.getForExaminee(questionnaireId));
    }
}
