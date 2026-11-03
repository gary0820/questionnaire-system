package com.guizhou.survey.exam.mapper.model;

import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.exam.entity.Answer;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 已答卷导出行：一次查询同时返回答卷和名单资料，避免每批再调用 auth 服务。
 */
@Data
public class SubmittedExportRow {

    private Long id;
    private Long userId;
    private Integer questionnaireId;
    private String answers;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String username;
    private String realName;
    private String schoolName;
    private String city;
    private String county;

    public Answer toAnswer() {
        Answer answer = new Answer();
        answer.setId(id);
        answer.setUserId(userId);
        answer.setQuestionnaireId(questionnaireId);
        answer.setAnswers(answers);
        answer.setCreateTime(createTime);
        answer.setUpdateTime(updateTime);
        return answer;
    }

    public UserBriefVO toUser() {
        return new UserBriefVO(userId, username, realName, schoolName, city, county);
    }
}
