package com.guizhou.survey.service;

import com.guizhou.survey.dto.ExamLoginRequestDTO;
import com.guizhou.survey.vo.ExamLoginVO;
import com.guizhou.survey.vo.ExamProfileVO;
import com.guizhou.survey.vo.ExamQuestionnaireGroupVO;

import java.util.List;

/**
 * 答卷端认证（学生 / 教师 / 校长）。
 *
 * <p>与后台的 AuthService 分开，是因为两者的"凭证"完全不同：
 * 后台验密码哈希，答卷端验名单匹配；以后答卷端大概率还要加
 * "同一人只能答一次"这类规则，混进 AuthService 会把两类逻辑搅在一起。
 */
public interface ExamAuthService {

    /**
     * 登录页级联选择器的选项 —— 一级按「身份 + 学段」分组，二级是具体问卷。
     *
     * <p>为什么由后端生成、而不是前端写死：后台每新增一套问卷，
     * 只要往 questionnaire 表插一行，登录页刷新就自动多一个选项，前端零改动。
     * 旧系统把 20 个选项硬编码在 Login.vue 里，加一套问卷要改前端 + 加 Controller + 加 CSV + 重新打包。
     *
     * <p>这个接口必须免登录（学生还没拿到 token 就要先选问卷）。
     */
    List<ExamQuestionnaireGroupVO> groups();

    /**
     * 问卷编号 + 账号 校验并签发 token。
     *
     * @throws com.guizhou.survey.common.BizException 账号不存在 / 停用 / 问卷已下线 / 身份不匹配时抛出
     */
    ExamLoginVO login(ExamLoginRequestDTO request);

    /**
     * 当前答卷者的完整档案 —— 前端刷新页面后用它恢复身份。
     *
     * @throws com.guizhou.survey.common.BizException 当前 token 不是答卷者 / 名单已被删除或停用时抛出
     */
    ExamProfileVO me();
}
