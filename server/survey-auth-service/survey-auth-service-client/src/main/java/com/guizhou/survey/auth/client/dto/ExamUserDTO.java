package com.guizhou.survey.auth.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 跨服务传输的答卷者档案（永远不含 password）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExamUserDTO {

    private Long id;

    private String username;

    private String realName;

    private String schoolName;

    /** 维度：市/州 */
    private String city;

    /** 维度：区县 */
    private String county;

    private String grade;

    private Integer roleId;

    /** 1 正常 / 0 停用 */
    private Integer status;
}
