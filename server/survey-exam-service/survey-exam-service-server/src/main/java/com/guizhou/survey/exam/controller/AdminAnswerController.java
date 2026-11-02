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
import java.io.OutputStreamWriter;
import java.io.Writer;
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
     * 某套问卷的未答卷人员：应答名单（启用中、角色映射到该卷）减去已交过该卷的人。
     *
     * @param query 分页参数、问卷与地区（必填）、可选姓名
     * @return 统一包装的分页结果
     */
    @GetMapping("/unsubmitted")
    @Operation(summary = "未答卷人员分页查询",
            description = "仅 admin；问卷和市必填，依赖 auth 按问卷筛应答名单，待 auth 接口到位后实现")
    public Result<UnsubmittedPageVO> unsubmitted(@Valid @ParameterObject UnsubmittedPageRequestDTO query) {
        return Result.ok(adminAnswerService.pageUnsubmitted(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "查看答卷详情", description = "仅 admin；返回答卷者信息、问卷结构、作答内容")
    public Result<AnswerDetailVO> getDetail(@PathVariable("id") Long id) {
        return Result.ok(adminAnswerService.getDetail(id));
    }

    /** 导出当前筛选条件下的全部已答卷，不受分页大小限制。 */
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    @Operation(summary = "导出已答卷", description = "仅 admin；按当前筛选条件导出全部提交记录")
    public void export(@Valid @ParameterObject AnswerPageRequestDTO query,
                       HttpServletResponse response) throws IOException {
        prepareDownload(response, "submitted-answers");
        Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8);
        adminAnswerExportService.exportSubmitted(query, writer);
        writer.flush();
    }

    /** 导出当前问卷和地区条件下的全部未答卷人员。 */
    @GetMapping(value = "/unsubmitted/export", produces = "text/csv;charset=UTF-8")
    @Operation(summary = "导出未答卷人员", description = "仅 admin；按当前问卷、地区、姓名条件导出全部未答卷人员")
    public void exportUnsubmitted(@Valid @ParameterObject UnsubmittedPageRequestDTO query,
                                  HttpServletResponse response) throws IOException {
        prepareDownload(response, "unsubmitted-users");
        Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8);
        adminAnswerExportService.exportUnsubmitted(query, writer);
        writer.flush();
    }

    private void prepareDownload(HttpServletResponse response, String prefix) {
        String timestamp = LocalDateTime.now(ZoneId.of("Asia/Shanghai"))
                .format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        response.setContentType(MediaType.parseMediaType("text/csv;charset=UTF-8").toString());
        response.setHeader("Content-Disposition", ContentDisposition.attachment()
                .filename(prefix + "-" + timestamp + ".csv", StandardCharsets.UTF_8)
                .build()
                .toString());
    }
}
