package com.guizhou.survey.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.auth.api.dto.ExamRoleSaveDTO;
import com.guizhou.survey.auth.api.vo.ExamRoleVO;
import com.guizhou.survey.auth.api.vo.RoleUserCountVO;
import com.guizhou.survey.auth.service.ExamRoleService;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色字典的管理端入口（{@code exam_role} 这一张表）。
 *
 * <p>为什么单独一个 Controller 而不是塞进 {@link ExamUserController}：
 * 那个类围绕的是 {@code exam_user}（答卷者这个人），这里是角色字典，
 * 按「一表一 Controller、类名跟表名」的约定分开。
 * 角色 × 问卷的映射是另一张表，在 {@code ExamRoleQuestionnaireController}。
 *
 * <p><b>类上不挂 {@code @RequestMapping}</b>：与项目其余 Controller 保持一致，
 * 每个方法写完整路径 —— 好处是 {@code grep /api/role/list} 直接能定位到方法，
 * 不用心算「类前缀 + 方法路径」拼出来是什么。
 *
 * <p><b>权限</b>：与 {@code /api/user/**} 一样，不在本服务校验 ——
 * 网关按前缀做端隔离（admin token 只能进管理端前缀），
 * 本服务只认网关注入的身份。新增前缀时网关路由必须同步加，
 * 否则请求到不了这里（网关找不到下游返回 503，不是 404）。
 */
// Tag 与 ExamRoleQuestionnaireController 用同一个 name：Knife4j 按 name 分组，
// 两个 Controller 的接口会并到「角色管理」一栏下，前端看文档不用来回切
@Tag(name = "角色管理")
@RestController
@RequiredArgsConstructor
public class ExamRoleController {

    private final ExamRoleService examRoleService;
    private final ExamUserService examUserService;

    /**
     * 全部角色（<b>含停用</b>），按 {@code sort_no} 升序。
     *
     * <p>为什么把停用的也返回：角色管理页要能看见停用角色并启用回来；
     * 名单页那种只要启用的场景走 {@code /api/role/options}。
     * 后端先过滤掉的话，停用过的角色在后台就彻底消失，只能改库捞回来。
     */
    @Operation(summary = "角色字典",
            description = "返回 exam_role 全部记录（含停用），按 sortNo 升序。"
                    + "角色管理页全要；名单页使用 /api/role/options")
    @SentinelResource(value = "roleList", blockHandler = "blockList")
    @GetMapping("/api/role/list")
    @RequirePermission(PermissionCodes.ANSWER_ROLE_VIEW)
    public Result<List<ExamRoleVO>> list() {
        return Result.ok(examRoleService.list());
    }

    /** 名单页只需启用角色，不要求角色管理权限。 */
    @Operation(summary = "启用角色选项", description = "名单页角色下拉专用，只返回启用角色")
    @SentinelResource(value = "roleOptions", blockHandler = "blockOptions")
    @GetMapping("/api/role/options")
    public Result<List<ExamRoleVO>> options() {
        PermissionChecker.requireAny(PermissionCodes.ROSTER_VIEW,
                PermissionCodes.ANSWER_ROLE_VIEW);
        return Result.ok(examRoleService.enabledOptions());
    }

    /** 答卷身份页面一次取齐全部角色人数，避免按角色循环查询名单。 */
    @Operation(summary = "答卷角色人数", description = "按当前账号数据范围统计每个角色的名单人数")
    @SentinelResource(value = "roleUserCounts", blockHandler = "blockUserCounts")
    @GetMapping("/api/role/user-counts")
    @RequirePermission(PermissionCodes.ANSWER_ROLE_VIEW)
    public Result<List<RoleUserCountVO>> userCounts() {
        PermissionChecker.require(PermissionCodes.ANSWER_ROLE_VIEW);
        return Result.ok(examUserService.countByRole());
    }

    /**
     * 新增角色。
     *
     * <p>{@code code} 的唯一性由 Service 挡（库里没有唯一索引）。
     * 新增<b>学生</b>角色时编码必须 {@code student_} 开头 + {@code _primary}/{@code _junior} 结尾，
     * 否则年级校验认不出学段。
     */
    @Operation(summary = "新增角色",
            description = "编码全局唯一（库里无唯一索引，应用层校验）；排序号不传按 0，状态不传按 1 启用。"
                    + "新增学生角色时编码须为 student_primary / student_junior，否则年级校验认不出学段")
    @SentinelResource(value = "roleCreate", blockHandler = "blockCreate")
    @PostMapping("/api/role")
    @RequirePermission(PermissionCodes.ANSWER_ROLE_ADD)
    public Result<Integer> create(@Valid @RequestBody ExamRoleSaveDTO dto) {
        return Result.ok(examRoleService.create(dto));
    }

    /**
     * 编辑角色：只能改名称 / 排序号 / 状态。
     *
     * <p>编码创建后不可修改 —— 学段靠它判断，改了会让年级校验静默失效。
     * 前端应把编码输入框置灰；这里再挡一道，防止绕过页面直接打接口。
     */
    @Operation(summary = "编辑角色",
            description = "只能改名称 / 排序号 / 状态；角色编码创建后不可修改（传了不同的编码会返回业务错误）。"
                    + "sortNo / status 传 null 表示不改")
    @SentinelResource(value = "roleUpdate", blockHandler = "blockUpdate")
    @PutMapping("/api/role/{id}")
    @RequirePermission(PermissionCodes.ANSWER_ROLE_EDIT)
    public Result<Void> update(@PathVariable("id") Integer id,
                               @Valid @RequestBody ExamRoleSaveDTO dto) {
        examRoleService.update(id, dto);
        return Result.ok();
    }

    private Result<List<ExamRoleVO>> blockList(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<List<ExamRoleVO>> blockOptions(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<List<RoleUserCountVO>> blockUserCounts(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Integer> blockCreate(ExamRoleSaveDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockUpdate(Integer id, ExamRoleSaveDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
}
