package com.guizhou.survey.exam.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerDetailVO;
import com.guizhou.survey.exam.api.vo.AnswerExportTaskVO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedCountVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedPageVO;
import com.guizhou.survey.exam.service.AdminAnswerExportTaskService;
import com.guizhou.survey.exam.service.AdminAnswerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * 管理端答题记录查询接口，仅管理员可查询已提交记录。
 * <p>路径不带 /api/exam 前缀：网关按 exam 路由 StripPrefix=2 转发，外部路径仍是 /api/exam/**。
 * 控制器若自带前缀，knife4j 网关聚合的调试地址会拼出双重 /api/exam 前缀。
 */
@RestController
@RequestMapping("/answer")
@RequiredArgsConstructor
@Tag(name = "答题记录管理", description = "已提交答题记录分页查询，仅管理员")
@RequirePermission(PermissionCodes.ANSWER_VIEW)
public class AdminAnswerController {

    private final AdminAnswerService adminAnswerService;
    private final AdminAnswerExportTaskService exportTaskService;

    /**
     * 按答卷者和问卷精确筛选提交记录，未传筛选条件时查询全部提交。
     *
     * @param query 分页参数与可选筛选条件
     * @return 统一包装的分页结果
     */
    @GetMapping("/page")
    @Operation(summary = "答题记录分页查询",
            description = "仅 admin；保留全部提交，按提交时间倒序、记录 ID 倒序排列，不返回整卷答案")
    public Result<AnswerPageVO> page(@Valid @ParameterObject AnswerPageRequestDTO query) {
        return Result.ok(adminAnswerService.page(query));
    }

    /** 分页查询未答卷人员；未指定问卷时按问卷 ID、人员 ID 顺序查询全部问卷。 */
    @GetMapping("/unsubmitted")
    @RequirePermission(PermissionCodes.ANSWER_UNSUBMITTED)
    @Operation(summary = "未答卷人员分页查询",
            description = "仅 admin；问卷可省略，支持地区、姓名和学校筛选，"
                    + "只返回当前页和是否还有下一页，精确总数通过独立接口获取")
    public Result<UnsubmittedPageVO> unsubmitted(@Valid @ParameterObject UnsubmittedPageRequestDTO query) {
        return Result.ok(adminAnswerService.pageUnsubmitted(query));
    }

    @GetMapping("/unsubmitted/count")
    @RequirePermission(PermissionCodes.ANSWER_UNSUBMITTED)
    @Operation(summary = "未答卷人员精确计数",
            description = "仅 admin；返回全部匹配问卷的未答卷总数和分问卷数量")
    public Result<UnsubmittedCountVO> countUnsubmitted(
            @Valid @ParameterObject UnsubmittedPageRequestDTO query) {
        return Result.ok(adminAnswerService.countUnsubmitted(query));
    }

    @GetMapping("/{id}")
    @RequirePermission(PermissionCodes.ANSWER_DETAIL)
    @Operation(summary = "查看答卷详情", description = "仅 admin；返回答卷者信息、问卷结构、作答内容")
    public Result<AnswerDetailVO> getDetail(@PathVariable("id") Long id) {
        return Result.ok(adminAnswerService.getDetail(id));
    }

    @PostMapping("/export/tasks")
    @RequirePermission(PermissionCodes.ANSWER_EXPORT)
    @Operation(summary = "创建已答卷异步导出任务",
            description = "仅 admin；后台生成 ZIP，轮询任务接口获取进度和下载票据")
    public Result<AnswerExportTaskVO> createSubmittedExportTask(
            @Valid @RequestBody AnswerExportRequestDTO query) {
        return Result.ok(exportTaskService.createSubmitted(query));
    }

    @PostMapping("/unsubmitted/export/tasks")
    @RequirePermission(PermissionCodes.ANSWER_UNSUBMITTED_EXPORT)
    @Operation(summary = "创建未答卷人员异步导出任务",
            description = "仅 admin；按当前问卷、地区、姓名、学校条件后台生成 ZIP")
    public Result<AnswerExportTaskVO> createUnsubmittedExportTask(
            @Valid @RequestBody UnsubmittedExportRequestDTO query) {
        return Result.ok(exportTaskService.createUnsubmitted(query));
    }

    @GetMapping("/export/tasks/{taskId}")
    @Operation(summary = "查询异步导出任务",
            description = "仅任务创建者本人可查询；已答卷和未答卷分别校验各自的导出权限")
    public Result<AnswerExportTaskVO> getExportTask(@PathVariable String taskId) {
        return Result.ok(exportTaskService.get(taskId));
    }

    /**
     * 使用短期随机票据下载。票据绑定任务所有者，避免把登录 token 放进 URL。
     */
    @GetMapping("/export/download")
    @Operation(summary = "下载异步导出 ZIP", description = "使用任务状态接口返回的短期下载票据")
    public ResponseEntity<Resource> downloadExport(@RequestParam String token) throws IOException {
        var download = exportTaskService.resolveDownload(token);
        return downloadHeaders(download).body(new FileSystemResource(download.path()));
    }

    /** 只校验票据和响应头，不读取导出文件，供浏览器在启动大文件下载前检查。 */
    @RequestMapping(value = "/export/download", method = RequestMethod.HEAD)
    public ResponseEntity<Void> checkExportDownload(@RequestParam String token) throws IOException {
        return downloadHeaders(exportTaskService.resolveDownload(token)).build();
    }

    private ResponseEntity.BodyBuilder downloadHeaders(AdminAnswerExportTaskService.ExportDownload download) throws IOException {
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.parseMediaType("application/zip"))
                .contentLength(Files.size(download.path()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(download.fileName(), StandardCharsets.UTF_8)
                        .build().toString());
    }
}
