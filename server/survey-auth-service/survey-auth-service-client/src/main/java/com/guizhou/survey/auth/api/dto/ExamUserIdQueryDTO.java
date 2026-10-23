package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 按姓名/地区筛答卷者 id 的入参。
 *
 * <p>三个条件都是可选的，但<b>至少要填一个</b> —— 不加 {@code @AssertTrue} 之类的注解，
 * 由 Service 手工判断后抛 {@code BizException}：注解只会给出「参数校验失败」，
 * 而这里需要让人看到的是「请至少填写姓名、市、区县中的一个条件」。
 *
 * <p>与 {@link ExamUserPageDTO} 的区别：那个是管理员名单页（可全空、带分页、出全字段），
 * 这个只服务于「先按条件筛出 id、再拿 id 去 brief 取摘要」这条内部链路，所以不出摘要。
 */
@Data
@Schema(description = "按姓名/地区筛答卷者 id 的入参（三个条件至少填一个）")
public class ExamUserIdQueryDTO {

    @Schema(description = "姓名，模糊匹配（手输，记不全也能搜到）", example = "赵")
    private String realName;

    @Schema(description = "市/州，精确匹配（下拉选，值固定）", example = "贵阳市")
    private String city;

    @Schema(description = "区县，精确匹配（下拉选，值固定）", example = "云岩区")
    private String county;
}
