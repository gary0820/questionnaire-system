package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.dto.SysUserBatchDeleteRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserImportRowDTO;
import com.guizhou.survey.auth.api.dto.SysUserPageRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserPasswordRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserUpdateRequestDTO;
import com.guizhou.survey.auth.api.vo.AreaAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.api.vo.SchoolAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.SysUserImportInstructionVO;
import com.guizhou.survey.auth.api.vo.SysUserImportOrgReferenceVO;
import com.guizhou.survey.auth.api.vo.SysUserImportResultVO;
import com.guizhou.survey.auth.api.vo.SysUserPageVO;
import com.guizhou.survey.auth.api.vo.SysUserVO;
import com.guizhou.survey.auth.service.SysUserService;
import com.guizhou.survey.auth.support.SysUserImportExcelReader;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.common.util.ExcelUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台账号维护（{@code sys_user}）：列表 / 导入 / 编辑 / 启停 / 重置密码 / 导出。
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
    private final SysUserImportExcelReader importExcelReader;

    /**
     * 全部后台账号。
     *
     * <p>不分页：这张表是"谁能进管理端"，正常就几个人到几十个人。
     * 仅系统管理员可看；辖区查看员不开放后台账号目录。
     */
    @Operation(summary = "后台账号列表",
            description = "返回全部后台账号（不含密码），按 id 升序；不分页（数量级只有几个到几十个）")
    @GetMapping("/api/user/admin/list")
    @RequirePermission(PermissionCodes.USER_VIEW)
    public Result<List<SysUserVO>> list() {
        return Result.ok(sysUserService.list());
}
    @Operation(summary = "后台账号分页", description = "按机构子树、角色和登录名/姓名/机构关键字筛选")
    @GetMapping("/api/user/admin/page")
    @RequirePermission(PermissionCodes.USER_VIEW)
    public Result<SysUserPageVO> page(SysUserPageRequestDTO dto) {
        return Result.ok(sysUserService.page(dto));
    }

    /**
     * 下载后台管理员导入模板。
     *
     * <p>第一页用于填写，第二页列出当前可用机构编码，第三页是字段规则。
     */
    @Operation(summary = "下载后台管理员导入模板",
            description = "包含账号导入页、机构编码参考页和填写说明页")
    @GetMapping("/api/user/admin/import-template")
    @RequirePermission(PermissionCodes.USER_IMPORT)
    public void downloadImportTemplate(HttpServletResponse response) {
        List<SysUserImportOrgReferenceVO> organizations = sysUserService.listImportOrgReferences();
        ExcelUtils.exportSheets(response, "后台管理员导入模板", List.of(
                new ExcelUtils.SheetData<>("账号导入", SysUserImportRowDTO.class, List.of()),
                new ExcelUtils.SheetData<>("机构编码参考", SysUserImportOrgReferenceVO.class, organizations),
                new ExcelUtils.SheetData<>("填写说明", SysUserImportInstructionVO.class,
                        SysUserImportInstructionVO.rows())
        ));
    }

    /** 导入市、区县、学校管理员；只新增账号，不覆盖已有账号。 */
    @Operation(summary = "导入后台管理员",
            description = "按“管理员类型 + sys_org.code”新增市、区县或学校管理员；失败行逐行返回原因")
    @PostMapping(value = "/api/user/admin/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission(PermissionCodes.USER_IMPORT)
    public Result<SysUserImportResultVO> importUsers(@RequestParam("file") MultipartFile file) {
        return Result.ok(sysUserService.importUsers(importExcelReader.read(file)));
    }

    /** 提交后台账号登录快照全量同步任务，立即返回 taskId。 */
    @Operation(summary = "提交后台账号登录快照同步任务",
            description = "异步执行：立即返回 taskId，后台分批同步 sys_user 全部账号，通过任务状态接口查询进度")
    @PostMapping("/api/user/admin/sync-login-snapshot")
    @RequirePermission(PermissionCodes.USER_SYNC)
    public Result<LoginSyncTaskVO> startLoginSnapshotSync() {
        return Result.ok(sysUserService.startLoginSnapshotSync());
    }

    /** 查询后台账号登录快照同步任务进度。 */
    @Operation(summary = "查询后台账号登录快照同步任务", description = "按 taskId 查询后台同步进度与最终结果")
    @GetMapping("/api/user/admin/sync-login-snapshot/{taskId}")
    @RequirePermission(PermissionCodes.USER_SYNC)
    public Result<LoginSyncTaskVO> getLoginSnapshotSyncTask(@PathVariable("taskId") String taskId) {
        return Result.ok(sysUserService.getLoginSnapshotSyncTask(taskId));
    }

    /** 批量删除普通后台账号；超级管理员、默认普通管理员和当前登录账号由服务层拒绝。 */
    @PostMapping("/api/user/admin/batch-delete")
    @RequirePermission(PermissionCodes.USER_REMOVE)
    public Result<Integer> batchDelete(@Valid @RequestBody SysUserBatchDeleteRequestDTO dto) {
        return Result.ok(sysUserService.batchDelete(dto.getIds()));
    }

    /** 导出学校管理员账号；文件名为“学校管理员账号.xlsx”。 */
    @GetMapping("/api/user/admin/school-export")
    @RequirePermission(PermissionCodes.USER_DOWNLOAD)
    public void exportSchoolAccounts(HttpServletResponse response) {
        ExcelUtils.export(response, "学校管理员账号", SchoolAccountExportRowVO.class,
                sysUserService.listSchoolAccountsForExport());
    }

    /** 导出直接绑定市州机构的后台账号。 */
    @GetMapping("/api/user/admin/city-export")
    @RequirePermission(PermissionCodes.USER_DOWNLOAD)
    public void exportCityAccounts(HttpServletResponse response) {
        ExcelUtils.export(response, "市管理员账号", AreaAccountExportRowVO.class,
                sysUserService.listCityAccountsForExport());
    }

    /** 导出直接绑定区县机构的后台账号。 */
    @GetMapping("/api/user/admin/county-export")
    @RequirePermission(PermissionCodes.USER_DOWNLOAD)
    public void exportCountyAccounts(HttpServletResponse response) {
        ExcelUtils.export(response, "区县管理员账号", AreaAccountExportRowVO.class,
                sysUserService.listCountyAccountsForExport());
    }

    /**
     * 编辑后台账号：只改姓名与角色。
     */
    @Operation(summary = "编辑后台账号",
            description = "只改姓名与角色；登录名、密码、状态各有自己的接口；仅 admin 可调用")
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
    @PutMapping("/api/user/admin/{id}/status")
    @RequirePermission(PermissionCodes.USER_STATUS)
    public Result<Void> updateStatus(@PathVariable("id") Long id,
                                     @RequestParam("status") Integer status) {
        sysUserService.updateStatus(id, status);
        return Result.ok();
    }

    /**
     * 重置密码。sys_user 保持明文密码。
     */
    @Operation(summary = "重置后台账号密码",
            description = "新密码明文入库；立即吊销该账号已有会话；仅 admin 可调用")
    @PutMapping("/api/user/admin/{id}/password")
    @RequirePermission(PermissionCodes.USER_RESET)
    public Result<Void> resetPassword(@PathVariable("id") Long id,
                                      @Valid @RequestBody SysUserPasswordRequestDTO dto) {
        sysUserService.resetPassword(id, dto.getPassword());
        return Result.ok();
    }
}
