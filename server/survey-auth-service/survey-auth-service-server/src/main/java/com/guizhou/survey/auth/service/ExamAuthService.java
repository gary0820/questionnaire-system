package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.client.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.client.vo.ExamLoginVO;
import com.guizhou.survey.auth.client.vo.ExamProfileVO;
import com.guizhou.survey.auth.client.vo.ExamQuestionnaireGroupVO;

import java.util.List;

/**
 * 答卷端认证（学生 / 教师 / 校长）。
 *
 * <p>与后台的 AuthService 分开，是因为两者的"凭证"完全不同：
 * 后台验密码哈希，答卷端验名单 + 角色映射。
 */
public interface ExamAuthService {

    /**
     * 登录页级联选择器的选项 —— 一级按「身份 + 学段」分组，二级是具体问卷。
     *
     * <p>问卷部分向题库服务现取，后台加一套已发布问卷，登录页刷新就自动多一个选项。
     *
     * <p>这个接口必须免登录（学生还没拿到 token 就要先选问卷）。
     */
    List<ExamQuestionnaireGroupVO> groups();

    /**
     * 问卷 + 账号 + 密码校验并签发 token。
     *
     * @throws com.guizhou.survey.common.api.BizException 账号不存在 / 停用 / 问卷已下线 / 身份不匹配时抛出
     */
    ExamLoginVO login(ExamLoginRequestDTO request);

    /**
     * 当前答卷者的完整档案 —— 前端刷新页面后用它恢复身份。
     *
     * @throws com.guizhou.survey.common.api.BizException 当前 token 不是答卷者 / 名单已被删除或停用时抛出
     */
    ExamProfileVO me();
}
