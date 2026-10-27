package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 名单导入结果 —— 一批一次，前端把各批汇总后展示。
 *
 * <p>为什么不是"成功 / 失败"两个数：导入有四种结局，前端要分开显示 ——
 * 新建多少、覆盖多少、因 {@code skipExisting} 跳过多少、失败明细多少。
 *
 * <p>{@code failed} 不单独存字段，直接由 {@code errors.size()} 得出：
 * 存两份迟早会不一致（漏加、重复加），派生才是唯一真相。
 *
 * <p>失败明细只回显行号与原因，<b>绝不回显密码</b>。
 */
@Data
@Schema(description = "名单导入结果")
public class ExamUserImportResultVO {

    @Schema(description = "新建的行数", example = "120")
    private int imported;

    @Schema(description = "按账号覆盖的行数", example = "30")
    private int updated;

    @Schema(description = "因 skipExisting=true 而跳过的已存在行数（仅续传重试用）", example = "0")
    private int skipped;

    @Schema(description = "失败明细，本批全部失败行")
    private List<RowError> errors = new ArrayList<>();

    @Schema(description = "失败行数（= errors 的条数）", example = "2")
    public int getFailed() {
        return errors.size();
    }

    /** 记一条失败，省得调用方每次手写 new + add。 */
    public void addError(Integer lineNo, String username, String reason) {
        RowError e = new RowError();
        e.setLineNo(lineNo);
        e.setUsername(username);
        e.setReason(reason);
        errors.add(e);
    }

    @Data
    @Schema(description = "单行失败原因")
    public static class RowError {

        @Schema(description = "Excel 行号（表头算第 1 行）", example = "7")
        private Integer lineNo;

        @Schema(description = "账号，便于定位", example = "gy001_s09")
        private String username;

        @Schema(description = "失败原因", example = "角色码不存在：teacher_x")
        private String reason;
    }
}
