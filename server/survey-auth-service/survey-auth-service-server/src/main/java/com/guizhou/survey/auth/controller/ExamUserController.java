package com.guizhou.survey.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamQuestionnaireGroupVO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.service.ExamAuthService;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 答卷者域的 HTTP 入口 —— 分「用户端」和「管理员端」两块，同一张表 exam_user。
 *
 * <p>为什么合成一个类：两块都是围绕 exam_user 这同一个人。拆成
 * {@code ExamAuthController} / {@code ExamUserController} 两个类时，名字高度相似，
 * 找接口得在两个文件间来回跳。合起来后看这一个文件就知道「答卷者能做什么、管理员能对答卷者做什么」。
 *
 * <p>两块路径前缀不同（{@code /api/exam} vs {@code /api/user}），所以类上只挂 {@code /api}，
 * 方法上写完整子路径 —— <b>URL 与拆分前逐字一致，网关路由和前端都不用改</b>。
 *
 * <p>端隔离由网关的 AuthGlobalFilter 做：examinee token 只能进 {@code /api/exam/**}，
 * admin token 只能进 {@code /api/user/**}。本服务不解析 JWT，身份来自网关注入的 {@code X-User-Info}。
 */
@Tag(name = "答卷者",
        description = "用户端 /api/exam/**（答卷者登录与会话）+ 管理员端 /api/user/**（管理员维护名单）")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ExamUserController {

    private final ExamAuthService examAuthService;
    private final ExamUserService examUserService;

    // ==================================================================================
    //  一、用户端：答卷者自己的操作（/api/exam/**）
    //
    //  网关这四条路由单独指向 auth 服务（见 nacos 的 survey-gateway-service.yaml，
    //  必须排在 /api/exam/** → exam 服务之前；顺序反了登录请求会被转给答题服务，表现 404）。
    //
    //  四条路径鉴权方式不同，别混：
    //    /questionnaires —— 免登录（网关白名单）。登录页一打开就要用它填下拉框
    //    /login          —— 免登录（网关白名单），此时还没有 token
    //    /me             —— 需登录。身份由网关解出放 X-User-Info，本服务不解析 JWT
    //    /logout         —— 免登录但幂等，允许"没有 token 也返回成功"
    // ==================================================================================

    /**
     * 登录页两级下拉：身份 → 该身份可答的问卷。
     *
     * <p>返回的是一棵树，不是平铺列表 —— 前端要按角色分组显示，
     * 平铺成「小学学生 / 小学学生问卷1 / 小学学生问卷2」反而要它自己再归一次组。
     */
    @Operation(summary = "登录页两级下拉", description = "免登录。一级 = 启用的角色，二级 = 该角色已发布且可答的问卷；草稿/归档不出现")
    @SentinelResource(value = "examQuestionnaires", blockHandler = "blockQuestionnaires")
    @GetMapping("/exam/questionnaires")
    public Result<List<ExamQuestionnaireGroupVO>> questionnaires() {
        return Result.ok(examAuthService.groups());
    }

    @Operation(summary = "答卷端登录", description = "免登录。账号 + 密码 + 选中的问卷；五道闸：账号存在 → 启用 → 角色启用 → 问卷已发布 → 该卷在角色映射内")
    @SentinelResource(value = "examLogin", blockHandler = "blockLogin")
    @PostMapping("/exam/login")
    public Result<ExamLoginVO> login(@Valid @RequestBody ExamLoginRequestDTO request) {
        return Result.ok(examAuthService.login(request));
    }

    @Operation(summary = "当前登录者档案", description = "需登录。刷新页面后用 token 换回身份与当前问卷；身份由网关解出注入 X-User-Info，本服务不解析 JWT")
    @SentinelResource(value = "examMe", blockHandler = "blockMe")
    @GetMapping("/exam/me")
    public Result<ExamProfileVO> me() {
        return Result.ok(examAuthService.profile());
    }

    @Operation(summary = "退出登录", description = "免登录但幂等：删 Redis 会话，没有 token 也返回成功")
    @SentinelResource(value = "examLogout", blockHandler = "blockLogout")
    @PostMapping("/exam/logout")
    public Result<Void> logout(
            @RequestHeader(value = AuthHeaders.AUTHORIZATION, required = false) String authorization) {
        examAuthService.logout(extractToken(authorization));
        return Result.ok();
    }

    // ----- 用户端的 Sentinel 降级处理 -----
    // 签名必须与被保护方法一致：参数相同 + 末尾多一个 BlockException

    private Result<List<ExamQuestionnaireGroupVO>> blockQuestionnaires(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<ExamLoginVO> blockLogin(ExamLoginRequestDTO request, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<ExamProfileVO> blockMe(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockLogout(String authorization, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    /**
     * 从 "Bearer xxx" 里摘出裸 token。
     *
     * <p>放在 Controller 而不是 Service：这是 HTTP 层的格式约定，
     * Service 只该处理"一个 token 字符串"，不该知道 Bearer 这个词。
     */
    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith(AuthHeaders.BEARER_PREFIX)) {
            return null;
        }
        return authorization.substring(AuthHeaders.BEARER_PREFIX.length()).trim();
    }

    // ==================================================================================
    //  二、管理员端：管理员维护答卷者名单（/api/user/**）
    //
    //  全部要 admin 登录。网关的 AuthGlobalFilter 验签 + 端隔离，
    //  答卷端的 examinee token 进不来（进来也是 403）。
    // ==================================================================================

    @Operation(summary = "名单分页",
            description = "按市/区县/角色筛选 + 账号姓名模糊搜索；五个条件全是可选的，不传 = 不限")
    @SentinelResource(value = "userPage", blockHandler = "blockPage")
    @GetMapping("/user/page")
    public Result<ExamUserPageVO> page(ExamUserPageDTO dto) {
        return Result.ok(examUserService.page(dto));
    }

    @Operation(summary = "新增答卷者",
            description = "账号不可重复（表上无唯一索引，应用层校验）；密码留空默认 123456，明文入库、首次登录后自动升级 BCrypt")
    @SentinelResource(value = "userCreate", blockHandler = "blockCreate")
    @PostMapping("/user")
    public Result<Long> create(@Valid @RequestBody ExamUserSaveDTO dto) {
        return Result.ok(examUserService.create(dto));
    }

    // ----- 管理员端的 Sentinel 降级处理 -----

    private Result<ExamUserPageVO> blockPage(ExamUserPageDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Long> blockCreate(ExamUserSaveDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
}
