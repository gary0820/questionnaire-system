package com.guizhou.survey.auth.api.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 当前辖区有应答名单的已发布问卷选项。@author survey @since 2026-11-10 */
@Data
@AllArgsConstructor
public class ScopeQuestionnaireVO {
    private Integer id;
    private String name;
    private Integer status;
    private Integer sortNo;
}
