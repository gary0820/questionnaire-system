package com.guizhou.survey.service;

import com.guizhou.survey.dto.ExamLoginRequest;
import com.guizhou.survey.vo.ExamLoginVO;
import com.guizhou.survey.vo.ExamProfileVO;

/**
 * 答卷端认证（学生 / 教师 / 校长）。
 *
 * <p>与后台的 AuthService 分开，是因为两者的"凭证"完全不同：
 * 后台验密码哈希，答卷端验名单匹配；以后答卷端大概率还要加
 * "同一人只能答一次"这类规则，混进 AuthService 会把两类逻辑搅在一起。
 */
public interface ExamAuthService {

    /**
     * 学号 + 姓名 校验并签发 token。
     *
     * @throws com.guizhou.survey.common.BizException 学号姓名不匹配 / 账号停用 / 未分配问卷时抛出
     */
    ExamLoginVO login(ExamLoginRequest request);

    /**
     * 当前答卷者的完整档案 —— 前端刷新页面后用它恢复身份。
     *
     * @throws com.guizhou.survey.common.BizException 当前 token 不是答卷者 / 名单已被删除或停用时抛出
     */
    ExamProfileVO me();
}
