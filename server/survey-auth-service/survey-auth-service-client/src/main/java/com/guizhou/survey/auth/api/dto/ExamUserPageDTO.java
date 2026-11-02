package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 答卷者名单分页查询入参。
 *
 * <p>七个筛选全是可选的（空 = 不限），所以一个校验注解都不加 ——
 * 这和 {@code ExamLoginRequestDTO}（登录三件套全必填）正好相反：
 * 分页查询没有"必填"概念，加 @NotBlank 反而是给前端找麻烦。
 */
@Data
@Schema(description = "答卷者名单分页查询入参")
public class ExamUserPageDTO {

    @Schema(description = "页码，从 1 开始", example = "1")
    private Integer page = 1;

    @Schema(description = "每页条数", example = "20")
    private Integer size = 20;

    @Schema(description = "市/州筛选，空 = 不限", example = "贵阳市")
    private String city;

    @Schema(description = "区县筛选，空 = 不限", example = "云岩区")
    private String county;

    @Schema(description = "角色 id 筛选，空 = 不限")
    private Integer roleId;

    @Schema(description = "账号或姓名前缀搜索", example = "赵")
    private String keyword;

    /** 独立账号前缀查询；新前端优先使用，避免与姓名 OR 后无法走单列索引。 */
    @Schema(description = "账号前缀", example = "gy001_s01")
    private String username;

    /** 独立姓名前缀查询；与账号同时填写时按 AND 组合，提高筛选精度。 */
    @Schema(description = "姓名前缀", example = "张")
    private String realName;

    @Schema(description = "学校名称模糊搜索，空 = 不限（校名没下拉可选，只能手输）", example = "贵阳市第一中学")
    private String schoolName;

    @Schema(description = "状态筛选：1 启用 / 0 停用，空 = 不限", example = "1")
    private Integer status;
}
