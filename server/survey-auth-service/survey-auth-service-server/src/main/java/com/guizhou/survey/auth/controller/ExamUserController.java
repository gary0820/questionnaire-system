package com.guizhou.survey.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPasswordRequestDTO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.ExamUserImportResultVO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.dto.ExamUserImportRowDTO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.LoginSyncBatchVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

/**
 * 答卷者域的全部 HTTP 入口 —— 三块，围绕的都是 {@code exam_user} 这同一个人：
 * <ol>
 *   <li><b>用户端</b>：答卷者自己登录、取档案、退出（{@code /api/exam/**}）；</li>
 *   <li><b>管理员端</b>：管理员维护名单（{@code /api/user/**}）；</li>
 *   <li><b>内部接口</b>：给 report 按条件筛人 + 批量补人名（{@code /inner/user/**}，服务间专用）。</li>
 * </ol>
 *
 * <p>为什么合成一个类：三块都是围绕 {@code exam_user} 这同一个人，
 * 看这一个文件就知道「答卷者能做什么、管理员能对他做什么、别的服务能查他什么」。
 *
 * <p><b>⚠️ 类上刻意不挂 {@code @RequestMapping}。</b> 三个前缀互不相同
 * （{@code /api/exam}、{@code /api/user}、{@code /inner/user}），而 Spring 的类级前缀
 * 与方法级路径是<b>拼接</b>关系，方法上写绝对路径覆盖不了类前缀。所以每个方法写完整路径。
 *
 * <p>端隔离由网关的 AuthGlobalFilter 做：examinee token 只能进 {@code /api/exam/**}，
 * admin token 只能进 {@code /api/user/**}；{@code /inner/**} 网关没有配路由，
 * 外部进不来，只由 {@code InnerAuthInterceptor} 校验 {@code X-Internal-Token} +
 * {@code X-Internal-Caller}。
 *
 * <p>本服务不解析 JWT，身份来自网关注入的 {@code X-User-Info}。
 */
@Tag(name = "答卷者",
        description = "用户端 /api/exam/**（答卷者登录与会话）+ 管理员端 /api/user/**（管理员维护名单）"
                + "；内部接口 /inner/user/** 单独归到「答卷者档案（内部接口）」分组")
@RestController
@RequiredArgsConstructor
public class ExamUserController {

    private final ExamUserService examUserService;

    // ==================================================================================
    //  一、用户端：答卷者自己的操作（/api/exam/**）
    //
    //  网关这五条路由单独指向 auth 服务（见 nacos 的 survey-gateway-service.yaml，
    //  必须排在 /api/exam/** → exam 服务之前；顺序反了登录请求会被转给答题服务，表现 404）。
    //
    //  各路径鉴权方式不同，别混：
    //    /login               —— 免登录（网关白名单），此时还没有 token
    //    /my-questionnaires   —— 需登录。角色从会话取
    //    /questionnaire/{id}  —— 需登录。选定本次作答的卷
    //    /me                  —— 需登录。身份由网关解出放 X-User-Info，本服务不解析 JWT
    //    /logout              —— 免登录但幂等，允许"没有 token 也返回成功"
    // ==================================================================================

    @Operation(summary = "答卷端登录", description = "免登录。账号 + 密码；校验四道闸：账号存在 → 密码正确 → 账号启用 → 角色启用")
    @SentinelResource(value = "examLogin", blockHandler = "blockLogin")
    @PostMapping("/api/exam/login")
    public Result<ExamLoginVO> login(@Valid @RequestBody ExamLoginRequestDTO request) {
        return Result.ok(examUserService.login(request));
    }

    /**
     * 列出「我这一角色能答的问卷」—— 登录后「选择问卷」页的数据源。
     *
     * <p>需登录。角色从会话里取，前端不用也不能传 —— 传了就能看别的角色挂了哪些卷。
     *
     * <p>⚠️ 返回的每条只有<b>问卷 id</b>，没有问卷名：{@code questionnaire} 表在
     * {@code survey_question} 库，属 question 服务，auth 的数据源连不到它。
     * 问卷名由前端从 question 服务的接口拿；在那之前前端降级显示「问卷 #id」。
     */
    @Operation(summary = "我可答的问卷", description = "需登录。返回当前登录者所属角色挂着的问卷 id 列表（角色从会话取，不需传参）")
    @SentinelResource(value = "examMyQuestionnaires", blockHandler = "blockMyQuestionnaires")
    @GetMapping("/api/exam/my-questionnaires")
    public Result<List<ExamRoleQuestionnaireVO.Item>> myQuestionnaires() {
        return Result.ok(examUserService.listMyQuestionnaires());
    }

    /**
     * 选定本次要答的问卷 —— 「选择问卷」页点「开始答题」时调。
     *
     * <p>需登录。服务端会校验「这套卷在不在你这个角色的清单里」，
     * 通过后把选定的 id 写回 Redis 会话，之后的答题、交卷都以它为准。
     */
    @Operation(summary = "选定本次作答的问卷", description = "需登录。校验该问卷在当前角色的可答清单里，通过后写回会话")
    @SentinelResource(value = "examSelectQuestionnaire", blockHandler = "blockSelectQuestionnaire")
    @PostMapping("/api/exam/questionnaire/{questionnaireId}")
    public Result<Integer> selectQuestionnaire(
            @PathVariable("questionnaireId") Integer questionnaireId,
            @RequestHeader(value = AuthHeaders.AUTHORIZATION, required = false) String authorization) {
        return Result.ok(examUserService.selectQuestionnaire(extractToken(authorization), questionnaireId));
    }

    @Operation(summary = "当前登录者档案", description = "需登录。刷新页面后用 token 换回身份与当前问卷；身份由网关解出注入 X-User-Info，本服务不解析 JWT")
    @SentinelResource(value = "examMe", blockHandler = "blockMe")
    @GetMapping("/api/exam/me")
    public Result<ExamProfileVO> me() {
        return Result.ok(examUserService.profile());
    }

    @Operation(summary = "退出登录", description = "免登录但幂等：删 Redis 会话，没有 token 也返回成功")
    @SentinelResource(value = "examLogout", blockHandler = "blockLogout")
    @PostMapping("/api/exam/logout")
    public Result<Void> logout(
            @RequestHeader(value = AuthHeaders.AUTHORIZATION, required = false) String authorization) {
        examUserService.logout(extractToken(authorization));
        return Result.ok();
    }

    // ----- 用户端的 Sentinel 降级处理 -----
    // 签名必须与被保护方法一致：参数相同 + 末尾多一个 BlockException

    private Result<ExamLoginVO> blockLogin(ExamLoginRequestDTO request, BlockException ex) {
        // 登录被限流时补一个 Retry-After：前端会按指数退避自己算，但服务端知道
        // 限流窗口的长度（1 秒），明确告诉它「至少等 2 秒再试」比让它盲目退避更准，
        // 也避免退避比窗口还短、重试回去仍落在同一个窗口里白试一次。
        // 只给登录加：其他接口的前端没有重试逻辑，加了也没人读。
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null && attributes.getResponse() != null) {
            attributes.getResponse().setHeader(HttpHeaders.RETRY_AFTER, "2");
        }
        return SentinelFallbacks.translate(ex);
    }

    private Result<List<ExamRoleQuestionnaireVO.Item>> blockMyQuestionnaires(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Integer> blockSelectQuestionnaire(Integer questionnaireId, String authorization, BlockException ex) {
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
            description = "按市/区县/角色筛选 + 账号姓名前缀搜索；五个条件全是可选的，不传 = 不限")
    @SentinelResource(value = "userPage", blockHandler = "blockPage")
    @GetMapping("/api/user/page")
    @RequirePermission(PermissionCodes.ROSTER_VIEW)
    public Result<ExamUserPageVO> page(ExamUserPageDTO dto) {
        return Result.ok(examUserService.page(dto));
    }

    @Operation(summary = "新增答卷者",
            description = "账号由 uk_username 唯一索引兜底，应用层预检查返回友好错误；"
                    + "密码留空默认 123456，明文入库、首次登录后自动升级 BCrypt")
    @SentinelResource(value = "userCreate", blockHandler = "blockCreate")
    @PostMapping("/api/user")
    @RequirePermission(PermissionCodes.ROSTER_ADD)
    public Result<Long> create(@Valid @RequestBody ExamUserSaveDTO dto) {
        return Result.ok(examUserService.create(dto));
    }

    /**
     * 编辑答卷者。账号不可改 —— 改了等于换人，历史答卷的 user_id 会对不上。
     *
     * <p>只改资料字段；空白会真的清空（编辑是显式修改，与导入的"空白不覆盖"相反）。
     */
    @Operation(summary = "编辑答卷者",
            description = "账号不可改；只改姓名/角色/学校/市/区县/年级；空白字段会被真正清空。"
                    + "密码与状态不在此接口（分别走重置密码、启停接口）")
    @SentinelResource(value = "userUpdate", blockHandler = "blockUpdate")
    @PutMapping("/api/user/{id}")
    @RequirePermission(PermissionCodes.ROSTER_EDIT)
    public Result<Void> update(@PathVariable("id") Long id, @Valid @RequestBody ExamUserSaveDTO dto) {
        examUserService.update(id, dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用。停用 = 软删：不能登录，但已提交的答卷全部保留。
     */
    @Operation(summary = "启用 / 停用答卷者",
            description = "status=1 启用 / 0 停用。停用后不能登录，已提交答卷保留（软删，不做物理删除）")
    @SentinelResource(value = "userUpdateStatus", blockHandler = "blockUpdateStatus")
    @PutMapping("/api/user/{id}/status")
    @RequirePermission(PermissionCodes.ROSTER_STATUS)
    public Result<Void> updateStatus(@PathVariable("id") Long id,
                                     @RequestParam("status") Integer status) {
        examUserService.updateStatus(id, status);
        return Result.ok();
    }

    /**
     * 重置密码。考生忘了密码由管理员在名单页设一个新的，**不需要旧密码**。
     *
     * <p>为什么不放在编辑接口里：编辑用的 {@code ExamUserSaveDTO} 一律不碰 password ——
     * 库里可能已是升级过的 BCrypt 密文，被一个空值覆盖就废了。两者分开，
     * 各自只有一个入口，不会互相误伤。
     */
    @Operation(summary = "重置答卷者密码",
            description = "管理员直接设新密码，不需要旧密码；明文入库，该账号首次登录成功后自动升级为 BCrypt")
    @SentinelResource(value = "userResetPassword", blockHandler = "blockResetPassword")
    @PutMapping("/api/user/{id}/password")
    @RequirePermission(PermissionCodes.ROSTER_RESET)
    public Result<Void> resetPassword(@PathVariable("id") Long id,
                                      @Valid @RequestBody ExamUserPasswordRequestDTO dto) {
        examUserService.resetPassword(id, dto.getPassword());
        return Result.ok();
    }
    /**
     * 批量导入名单（一次请求 = 一批，前端把 CSV 解析好、按 ≤2000 行切好再发）。
     *
     * <p>为什么收 JSON 数组而不是 multipart 文件：27 万人的名单由浏览器流式读取、
     * 边读边分批上送，服务端内存只压在一批上，不用接文件、不用写 Excel 解析。
     *
     * <p>逐行独立：一行不合格只记进 errors，其余照进，不整批回滚。
     * 返回 imported / updated / skipped / errors，前端按批累加后展示。
     */
    @Operation(summary = "批量导入名单",
            description = "前端按 ≤2000 行一批提交；已存在账号按账号覆盖（不覆盖密码/状态）；"
                    + "skipExisting=true 时已存在账号直接跳过，仅断点续传重试用")
    @SentinelResource(value = "userImport", blockHandler = "blockImport")
    @PostMapping("/api/user/import")
    @RequirePermission(PermissionCodes.ROSTER_IMPORT)
    public Result<ExamUserImportResultVO> importUsers(
            @RequestBody List<ExamUserImportRowDTO> rows,
            @RequestParam(value = "skipExisting", required = false, defaultValue = "false") boolean skipExisting) {
        return Result.ok(examUserService.importUsers(rows, skipExisting));
    }

    /**
     * 把名单同步成 Redis 里的登录快照，加速开考时的登录。
     *
     * <p><b>按批推进</b>：前端从 afterId 为空开始循环，用返回的 nextAfterId 继续，
     * 直到 done=true。几十万行不放在一次请求里 —— 那会撞上网关读超时，也看不到进度。
     *
     * <p>第一批传 {@code reset=true} 先整份清空：名单里删掉的人若留在快照里，还能凭它登录。
     */
    @Operation(summary = "同步登录快照到 Redis",
            description = "按批推进：第一批 reset=true 清空重建，之后带上一批返回的 nextAfterId 继续，直到 done=true")
    @SentinelResource(value = "userSyncLoginSnapshot", blockHandler = "blockSyncLoginSnapshot")
    @PostMapping("/api/user/sync-login-snapshot")
    @RequirePermission(PermissionCodes.ROSTER_SYNC)
    public Result<LoginSyncBatchVO> syncLoginSnapshot(
            @RequestParam(value = "afterId", required = false) Long afterId,
            @RequestParam(value = "limit", required = false) Integer limit,
            @RequestParam(value = "reset", required = false, defaultValue = "false") boolean reset) {
        return Result.ok(examUserService.syncLoginSnapshot(afterId, limit, reset));
    }

    // ----- 管理员端的 Sentinel 降级处理 -----

    private Result<LoginSyncBatchVO> blockSyncLoginSnapshot(
            Long afterId, Integer limit, boolean reset, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<ExamUserPageVO> blockPage(ExamUserPageDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
    private Result<Long> blockCreate(ExamUserSaveDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockUpdate(Long id, ExamUserSaveDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockUpdateStatus(Long id, Integer status, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockResetPassword(Long id, ExamUserPasswordRequestDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
    private Result<ExamUserImportResultVO> blockImport(List<ExamUserImportRowDTO> rows, boolean skipExisting,
                                                       BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
    // ==================================================================================
    //  三、内部接口：服务间调用专用（/inner/user/**）
    //
    //  网关没有为 /inner/** 配路由，外部请求从公网进不来；
    //  调用方由 survey-common 的 InnerAuthInterceptor 校验
    //  X-Internal-Token + X-Internal-Caller。
    //
    //  为什么 report 不直接连库查 exam_user：按「一表一主」，这张表只有本服务能写能读。
    //  而且 exam_user 里有 password 列，让别的服务持有它的读权限，迟早有人在那边 SELECT *。
    //
    //  ⚠️ 方法上的 {@code @Operation(tags = ...)} 会让它在 Knife4j 里单独成一组，
    //  不与上面的业务接口混在一起 —— 内部接口不该出现在前端的接口清单里。
    // ==================================================================================

    /**
     * 按姓名/地区/问卷筛出答卷者 id 列表。
     *
     * <p>为什么只返回 id 不给摘要：这一步是"筛"，筛的代价要压到最低 ——
     * SQL 只取主键一列，能走索引，筛完再决定要不要为这几百人去拉档案。
     * 摘要另有 {@code /inner/user/brief}，两个接口配合用。
     *
     * <p>入参<b>不能为空</b>（全空要报错，不是返回全表）：五个条件都空时筛选条件为零，
     * 调用方拿到的必然是几十万人，既慢又没人用得上。
     *
     * <p>传了 {@code questionnaireId} 就是「这套卷的应签名单」：只返回 status=1、
     * 且角色在 exam_role_questionnaire 里挂到这套卷的人。report 拿它减掉已交名单
     * 就是未提交名单。批量调用应传 afterId + limit 做键集分页；
     * 不传 limit 时保持旧的全量返回行为。
     */
    @Operation(summary = "按姓名/地区/问卷筛答卷者 id", tags = "答卷者档案（内部接口）",
            description = "五项条件至少填一个（全空报错）；姓名/学校前缀、市/区县精确；"
                    + "传 questionnaireId 时只返回该卷应签的人（status=1 且角色挂到这套卷）；"
                    + "返回 id 列表按 id 升序；可用 afterId + limit（最多 50000）键集分页，"
                    + "不传 limit 时保持旧的全量返回行为")
    @Hidden
    @SentinelResource(value = "innerUserIdList", blockHandler = "blockListIds")
    @PostMapping("/inner/user/ids")
    public Result<List<Long>> listIds(@RequestBody ExamUserIdQueryDTO dto) {
        return Result.ok(examUserService.listIdsByCondition(dto));
    }

    private Result<List<Long>> blockListIds(ExamUserIdQueryDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    /**
     * 按 id 批量取档案摘要。
     *
     * <p>为什么是批量而不是 {@code GET /{id}}：report 拿到的是一份问卷几万行 answer，
     * 每行都要把 userId 换成人名/学校。单查是 N 次 HTTP，批量是一次调用内部分批查库。
     *
     * <p>{@code required = false}：空 body 不该报 400 —— 报表某次筛选结果为空时
     * 调用方懒得判空，直接传 null 也应该拿到空列表，而不是一个异常。
     */
    @Operation(summary = "按 id 批量取档案摘要", tags = "答卷者档案（内部接口）",
            description = "入参为 answer 行里的 userId 集合（允许空/含 null/重复）；"
                    + "返回 id / 账号 / 姓名 / 学校 / 市 / 区县，按 id 升序；查不到的 id 不出现在结果里")
    @Hidden
    @SentinelResource(value = "innerUserBrief", blockHandler = "blockListBrief")
    @PostMapping("/inner/user/brief")
    public Result<List<UserBriefVO>> listBrief(@RequestBody(required = false) List<Long> ids) {
        return Result.ok(examUserService.listBriefByIds(ids));
    }

    @Operation(summary = "按用户集合统计市州区县人数", tags = "答卷者档案（内部接口）")
    @Hidden
    @PostMapping("/inner/user/region-counts")
    public Result<List<UserRegionCountVO>> countRegionsByIds(
            @RequestBody(required = false) List<Long> ids) {
        return Result.ok(examUserService.countRegionsByIds(ids));
    }

    /**
     * 按市/州统计某套卷的应签人数 —— report「各市州提交进度」的<b>分母</b>。
     *
     * <p>为什么不复用 {@code /inner/user/ids} 拿全量 id 让调用方自己分组：
     * 那要跨服务搬几万个 id 过去，再为每个人查一次地区（N 次查询或一个超大 IN）。
     * 这条在库里直接 GROUP BY，无论应签几万人，返回的都只有几十行。
     *
     * <p>口径与 {@code /inner/user/ids} 传 questionnaireId 时严格一致
     * （status=1 且角色挂到这套卷），所以「各市州人数之和」恒等于该卷应签总数，
     * 报表的分子分母不会自相矛盾。
     */
    @Operation(summary = "按市州统计应签人数", tags = "答卷者档案（内部接口）",
            description = "入参为问卷 id；返回每个市/州一行 {city, count}，按 city 升序；"
                    + "city 可能为 null（该批人未填写地区）；该卷无应签人时返回空列表")
    @Hidden
    @SentinelResource(value = "innerUserCountByCity", blockHandler = "blockCountByCity")
    @GetMapping("/inner/user/count-by-city")
    public Result<List<CityUserCountVO>> countByCity(
            @RequestParam("questionnaireId") Integer questionnaireId) {
        return Result.ok(examUserService.countByCity(questionnaireId));
    }

    /**
     * 按市/州 + 区县统计某套卷的应签人数 —— report「市州明细」下拉看各区县的<b>分母</b>。
     *
     * <p>与 {@code /inner/user/count-by-city} 同一套口径，只是多分一层：
     * 所以同一市州的区县之和，恒等于该市州那一行的人数。
     *
     * <p>一次返回全省所有区县（几百行），不做「按市请求」—— 前端本地分组，
     * 展开任意市州都不再发请求。
     */
    @Operation(summary = "按市州+区县统计应签人数", tags = "答卷者档案（内部接口）",
            description = "入参为问卷 id；返回每个区县一行 {city, county, count}，"
                    + "按 city、county 升序；city / county 可能为 null（未填写）")
    @Hidden
    @SentinelResource(value = "innerUserCountByCounty", blockHandler = "blockCountByCounty")
    @GetMapping("/inner/user/count-by-county")
    public Result<List<CityCountyCountVO>> countByCounty(
            @RequestParam("questionnaireId") Integer questionnaireId) {
        return Result.ok(examUserService.countByCounty(questionnaireId));
    }

    /**
     * Sentinel 降级处理：签名必须和被保护的方法一致（参数相同 + 末尾多一个 BlockException）。
     */
    private Result<List<UserBriefVO>> blockListBrief(List<Long> ids, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<List<CityUserCountVO>> blockCountByCity(Integer questionnaireId, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<List<CityCountyCountVO>> blockCountByCounty(Integer questionnaireId, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
}
