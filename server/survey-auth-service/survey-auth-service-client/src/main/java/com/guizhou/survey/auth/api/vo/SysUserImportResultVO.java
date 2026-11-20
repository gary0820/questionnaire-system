package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 后台管理员导入结果；按行处理，正确行不受失败行影响。 */
@Data
@Schema(description = "后台管理员导入结果")
public class SysUserImportResultVO {

    @Schema(description = "有效数据行总数", example = "20")
    private int total;

    @Schema(description = "成功新增账号数", example = "18")
    private int imported;

    @Schema(description = "市管理员新增数", example = "1")
    private int cityImported;

    @Schema(description = "区县管理员新增数", example = "2")
    private int countyImported;

    @Schema(description = "学校管理员新增数", example = "15")
    private int schoolImported;

    @Schema(description = "失败行数")
    public int getFailed() {
        return errors.size();
    }

    @Schema(description = "失败明细")
    private List<RowError> errors = new ArrayList<>();

    @Schema(description = "导入结果摘要")
    private String message;

    public void addImported(String adminType) {
        imported++;
        if ("市管理员".equals(adminType)) {
            cityImported++;
        } else if ("区县管理员".equals(adminType)) {
            countyImported++;
        } else if ("学校管理员".equals(adminType)) {
            schoolImported++;
        }
    }

    public void addError(Integer lineNo, String username, String reason) {
        RowError error = new RowError();
        error.setLineNo(lineNo);
        error.setUsername(username);
        error.setReason(reason);
        errors.add(error);
    }

    @Data
    @Schema(description = "导入失败行")
    public static class RowError {
        @Schema(description = "Excel 行号", example = "3")
        private Integer lineNo;
        @Schema(description = "登录名（如果已填写）")
        private String username;
        @Schema(description = "失败原因")
        private String reason;
    }
}
