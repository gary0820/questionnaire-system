package com.guizhou.survey.exam.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerDetailVO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedPageVO;
import com.guizhou.survey.exam.service.AdminAnswerExportService;
import com.guizhou.survey.exam.service.AdminAnswerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 管理端答题记录查询接口，仅管理员可查询已提交记录。
 * <p>路径不带 /api/exam 前缀：网关按 exam 路由 StripPrefix=2 转发，外部路径仍是 /api/exam/**。
 * 控制器若自带前缀，knife4j 网关聚合的调试地址会拼出双重 /api/exam 前缀。
 */
@RestController
@RequestMapping("/answer")
@RequiredArgsConstructor
@Tag(name = "答题记录管理", description = "已提交答题记录分页查询，仅管理员")
public class AdminAnswerController {

    private final AdminAnswerService adminAnswerService;
    private final AdminAnswerExportService adminAnswerExportService;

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

    /**
     * 分页查询未答卷人员。
     * <p>每行代表一个“用户 × 问卷”组合，问卷、地区、姓名和学校条件均可选。
     *
     * @param query 分页参数与可选筛选条件
     * @return 统一包装的未答卷人员分页结果
     */
    @GetMapping("/unsubmitted")
    @Operation(summary = "未答卷人员分页查询",
            description = "仅 admin；默认查询全部问卷的应签未交组合，支持问卷、地区、姓名和学校筛选")
    public Result<UnsubmittedPageVO> unsubmitted(@Valid @ParameterObject UnsubmittedPageRequestDTO query) {
        return Result.ok(adminAnswerService.pageUnsubmitted(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "查看答卷详情", description = "仅 admin；返回答卷者信息、问卷结构、作答内容")
    public Result<AnswerDetailVO> getDetail(@PathVariable("id") Long id) {
        return Result.ok(adminAnswerService.getDetail(id));
    }

    /** 导出已答卷 Excel；全部问卷时每个问卷写入独立 Sheet。 */
    @GetMapping(value = "/export/xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    @Operation(summary = "导出已答卷 Excel",
            description = "仅 admin；全部问卷时每个问卷一个 Sheet，选中单卷时只导出该卷")
    public void exportXlsx(@Valid @ParameterObject AnswerPageRequestDTO query,
                           HttpServletResponse response) throws IOException {
        prepareDownload(response, "submitted-answers",
                "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        adminAnswerExportService.exportSubmittedWorkbook(query, response.getOutputStream());
    }

    /** 导出当前筛选条件下的全部未答卷人员 Excel。 */
    @GetMapping(value = "/unsubmitted/export/xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    @Operation(summary = "导出未答卷人员 Excel",
            description = "仅 admin；按当前问卷、地区、姓名条件导出全部未答卷人员")
    public void exportUnsubmittedXlsx(@Valid @ParameterObject UnsubmittedPageRequestDTO query,
                                      HttpServletResponse response) throws IOException {
        prepareDownload(response, "unsubmitted-users",
                "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        adminAnswerExportService.exportUnsubmittedWorkbook(query, response.getOutputStream());
    }

    private void prepareDownload(HttpServletResponse response, String prefix, String extension,
                                 String contentType) {
        String timestamp = LocalDateTime.now(ZoneId.of("Asia/Shanghai"))
                .format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        response.setContentType(MediaType.parseMediaType(contentType).toString());
        response.setHeader("Content-Disposition", ContentDisposition.attachment()
                .filename(prefix + "-" + timestamp + "." + extension, StandardCharsets.UTF_8)
                .build()
                .toString());
    }
}
