package com.guizhou.survey.question.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 跨服务传输的问卷信息。
 *
 * <p>只带调用方真正用得上的字段：auth 服务需要 id / name / status，
 * 别把 allowMultiple、createTime 这些塞进来增加两边的耦合面。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionnaireDTO {

    private Integer id;

    private String name;

    /** 0 草稿 / 1 已发布 / 2 已归档 */
    private Integer status;

    private Integer sortNo;
}
