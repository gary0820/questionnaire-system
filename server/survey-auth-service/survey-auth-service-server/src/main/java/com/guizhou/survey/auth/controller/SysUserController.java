package com.guizhou.survey.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.auth.api.dto.SysUserCreateRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserBatchDeleteRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserPageRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserPasswordRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserUpdateRequestDTO;
import com.guizhou.survey.auth.api.vo.SysUserPageVO;
import com.guizhou.survey.auth.api.vo.SysUserVO;
import com.guizhou.survey.auth.api.vo.SysUserCreateResultVO;
import com.guizhou.survey.auth.service.SysUserService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import com.guizhou.survey.common.util.CsvUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.List;

/**
 * 后台账号维护（{@code sys_user}）：新增 / 编辑 / 启停 / 重置密码。
 *
 * <p><b>为什么不并进 {@link AdminAuthController}</b>：那个类管的是"认证"
 * （{@code /api/auth/**}，免登录也能访问、全站共用的入口前缀），
 * 这里管的是"账号维护"（{@code /api/user/admin/**}，要求已登录且 admin）。
 * 把管理接口挂到认证前缀下会破坏该前缀"谁都能来登录"的语义，
 * 也让网关的白名单规则变得难写。
 *
 * <p><b>为什么路径里多一层 {@code /admin}</b>：{@code /api/user/**} 已经是答卷者名单
 * （{@code exam_user}）。两张表、两类人，前缀必须能一眼分清 ——
 * 混在一起迟早出现"要改答卷者却改到了后台账号"。
 */
@Tag(name = "后台账号",
        description = "管理端账号维护 /api/user/admin/**（sys_user 表：admin 全权 / viewer 只读）")
@RestController
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService sysUserService;

    /**
     * 全部后台账号。
     *
     * <p>不分页：这张表是"谁能进管理端"，正常就几个人到几十个人。
     * 仅系统管理员可看；辖区查看员不开放后台账号目录。
     */
    @Operation(summary = "后台账号列表",
            description = "返回全部后台账号（不含密码），按 id 升序；不分页（数量级只有几个到几十个）")
    @SentinelResource(value = "sysUserList", blockHandler = "blockList")
    @GetMapping("/api/user/admin/list")
    @RequirePermission(PermissionCodes.USER_VIEW)
    public Result<List<SysUserVO>> list() {
        return Result.ok(sysUserService.list());
    }

    @Operation(summary = "后台账号分页", description = "按机构子树、角色和登录名/姓名/机构关键字筛选")
    @SentinelResource(value = "sysUserPage", blockHandler = "blockPage")
    @GetMapping("/api/user/admin/page")
    @RequirePermission(PermissionCodes.USER_VIEW)
    public Result<SysUserPageVO> page(SysUserPageRequestDTO dto) {
        return Result.ok(sysUserService.page(dto));
    }

    /**
     * 新增后台账号。密码入库前 BCrypt 加密。
     */
    @Operation(summary = "新增后台账号",
            description = "登录名创建后不可修改；初始密码入库前 BCrypt 加密；仅 admin 可调用")
    @SentinelResource(value = "sysUserCreate", blockHandler = "blockCreate")
    @PostMapping("/api/user/admin")
    @RequirePermission(PermissionCodes.USER_ADD)
    public Result<SysUserCreateResultVO> create(@Valid @RequestBody SysUserCreateRequestDTO dto) {
        return Result.ok(sysUserService.create(dto));
    }

    /** 批量删除普通后台账号；超级管理员和当前登录账号由服务层拒绝。 */
    @PostMapping("/api/user/admin/batch-delete")
    @RequirePermission(PermissionCodes.USER_REMOVE)
    public Result<Integer> batchDelete(@Valid @RequestBody SysUserBatchDeleteRequestDTO dto) {
        return Result.ok(sysUserService.batchDelete(dto.getIds()));
    }

    /** 导出学校管理员账号；不含任何管理员密码。 */
    @GetMapping("/api/user/admin/school-export")
    @RequirePermission(PermissionCodes.USER_DOWNLOAD)
    public ResponseEntity<byte[]> exportSchoolAccounts() {
        StringBuilder csv = new StringBuilder("\uFEFF市州,区县,学校,学校机构编码,登录账号,姓名,角色,状态,默认密码,创建时间\r\n");
        sysUserService.listSchoolAccountsForExport().forEach(row -> csv
                .append(CsvUtils.cell(row.getCity())).append(',')
                .append(CsvUtils.cell(row.getCounty())).append(',')
                .append(CsvUtils.cell(row.getSchool())).append(',')
                .append(CsvUtils.cell(row.getSchoolCode())).append(',')
                .append(CsvUtils.cell(row.getUsername())).append(',')
                .append(CsvUtils.cell(row.getRealName())).append(',')
                .append(CsvUtils.cell(row.getRoleName())).append(',')
                .append(CsvUtils.cell(row.getStatus())).append(',')
                .append(CsvUtils.cell(row.getDefaultPassword())).append(',')
                .append(CsvUtils.cell(row.getCreateTime())).append("\r\n"));
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=school-accounts.csv")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /**
     * 编辑后台账号：只改姓名与角色。
     */
    @Operation(summary = "编辑后台账号",
            description = "只改姓名与角色；登录名、密码、状态各有自己的接口；仅 admin 可调用")
    @SentinelResource(value = "sysUserUpdate", blockHandler = "blockUpdate")
    @PutMapping("/api/user/admin/{id}")
    @RequirePermission(PermissionCodes.USER_EDIT)
    public Result<Void> update(@PathVariable("id") Long id,
                               @Valid @RequestBody SysUserUpdateRequestDTO dto) {
        sysUserService.update(id, dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用。<b>停用会顺带吊销该账号的全部 Redis 会话</b>。
     */
    @Operation(summary = "启用 / 停用后台账号",
            description = "status=1 启用 / 0 停用；停用会立即吊销该账号全部 Redis 会话"
                    + "（网关不查库，不删会话旧 token 仍可用）；不允许停用自己；仅 admin 可调用")
    @SentinelResource(value = "sysUserUpdateStatus", blockHandler = "blockUpdateStatus")
    @PutMapping("/api/user/admin/{id}/status")
    @RequirePermission(PermissionCodes.USER_STATUS)
    public Result<Void> updateStatus(@PathVariable("id") Long id,
                                     @RequestParam("status") Integer status) {
        sysUserService.updateStatus(id, status);
        return Result.ok();
    }

    /**
     * 重置密码。sys_user 存的是 BCrypt 密文，写入前必须加密。
     */
    @Operation(summary = "重置后台账号密码",
            description = "新密码入库前 BCrypt 加密；立即吊销该账号已有会话；仅 admin 可调用")
    @SentinelResource(value = "sysUserResetPassword", blockHandler = "blockResetPassword")
    @PutMapping("/api/user/admin/{id}/password")
    @RequirePermission(PermissionCodes.USER_RESET)
    public Result<Void> resetPassword(@PathVariable("id") Long id,
                                      @Valid @RequestBody SysUserPasswordRequestDTO dto) {
        sysUserService.resetPassword(id, dto.getPassword());
        return Result.ok();
    }

    // ----- Sentinel 降级：签名必须与被保护方法一致（参数相同 + 末尾多一个 BlockException）-----

    private Result<List<SysUserVO>> blockList(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<SysUserPageVO> blockPage(SysUserPageRequestDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<SysUserCreateResultVO> blockCreate(SysUserCreateRequestDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockUpdate(Long id, SysUserUpdateRequestDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockUpdateStatus(Long id, Integer status, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockResetPassword(Long id, SysUserPasswordRequestDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
}
