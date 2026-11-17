package com.guizhou.survey.auth.api.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 导出所需的答卷者 ID 和原始学校编码。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserSchoolIdVO {
    private Long userId;
    private String schoolId;
}
