package com.guizhou.survey.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 答卷端登录成功后返回给前端的信息。
 *
 * <p>为什么把 schoolName / grade / quizCode 一起返回：
 * 学生登录后第一屏就要显示"贵阳市第一中学 八年级 张伟同学"，
 * 这些一旦不返，前端就得再发一次请求去查 —— 多一次往返、多一个接口、多一处权限要考虑。
 * 这里返回的都是学生自己的信息，不存在越权。
 */
@Data
@AllArgsConstructor
public class ExamLoginVO {

    private String token;

    private Long rosterId;
    private String username;
    private String realName;

    /** student / teacher / principal */
    private String audience;

    /** 应填问卷编号 */
    private String quizCode;

    private String schoolCode;
    private String schoolName;
    private String grade;
}
