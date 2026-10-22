package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamQuestionnaireGroupVO;

import java.util.List;

/**
 * 答卷端认证（学生 / 教师 / 校长 / 学校账号）。
 *
 * <p>与后台认证（{@link AdminAuthService}）分开两个接口，共用一套 JWT + Redis 会话，
 * 靠 {@code LoginUser.role = examinee} 区分。分开的理由是两者的校验规则完全不同：
 * 后台只验账号密码，答卷端还要验「这套卷在不在你角色的清单里」。
 */
public interface ExamAuthService {

    /**
     * 登录页两级下拉的数据源。<b>免登录</b>。
     *
     * @return 一级 = 启用的角色，二级 = 该角色挂了且已发布的问卷；没有可答问卷的角色不出现
     */
    List<ExamQuestionnaireGroupVO> groups();

    /** 登录：问卷 + 账号 + 密码，成功后签发 token 并写 Redis 会话 */
    ExamLoginVO login(ExamLoginRequestDTO request);

    /** 取当前答卷者档案（刷新页面后靠它恢复身份），从网关注入的身份头还原 */
    ExamProfileVO profile();

    /** 登出：吊销 Redis 会话。幂等 —— token 为空或已过期都算成功 */
    void logout(String token);
}
