package com.guizhou.survey.auth.service;

import org.springframework.stereotype.Service;

/**
 * 名单导入模板的唯一定义位置。
 *
 * <p>模板列名和顺序必须与 {@code ExamUserImportRowDTO}、CSV 解析规则保持一致。
 * 由后端下发可以避免前端静态文件与接口字段长期不同步。
 */
@Service
public class ImportTemplateService {

    private static final String UTF8_BOM = "\uFEFF";
    private static final String ROSTER_HEADER = "账号,密码,姓名,角色码,学校,年级,市,区,学校ID";
    private static final String SCHOOL_ID_HEADER = "账号,学校ID";

    /** 完整名单导入模板，固定九列。 */
    public ImportTemplate rosterTemplate() {
        return new ImportTemplate("名单导入模板.csv", UTF8_BOM + ROSTER_HEADER + "\r\n");
    }

    /** 历史账号补录学校ID模板，只允许两列。 */
    public ImportTemplate schoolIdTemplate() {
        return new ImportTemplate("学校ID补录模板.csv", UTF8_BOM + SCHOOL_ID_HEADER + "\r\n");
    }

    public record ImportTemplate(String filename, String content) {
    }
}
