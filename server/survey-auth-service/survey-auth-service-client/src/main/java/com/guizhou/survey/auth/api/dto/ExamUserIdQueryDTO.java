package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 按姓名/地区/问卷筛答卷者 id 的入参。
 *
 * <p>问卷、姓名、市、区县、学校都是可选的，但<b>至少要填一个</b> —— 不加
 * {@code @AssertTrue} 之类的注解，
 * 由 Service 手工判断后抛 {@code BizException}：注解只会给出「参数校验失败」，
 * 而这里需要让人看到的是「请至少填写问卷、姓名、市、区县、学校中的一个条件」。
 *
 * <p>与 {@link ExamUserPageDTO} 的区别：那个是管理员名单页（可全空、带分页、出全字段），
 * 这个只服务于「先按条件筛出 id、再拿 id 去 brief 取摘要」这条内部链路，所以不出摘要。
 */
@Data
@Schema(description = "按姓名/地区/学校/问卷筛答卷者 id 的入参"
        + "（至少填一个条件）")
public class ExamUserIdQueryDTO {

    @Schema(description = "姓名前缀（手输，按开头匹配）", example = "赵")
    private String realName;

    @Schema(description = "市/州，精确匹配（下拉选，值固定）", example = "贵阳市")
    private String city;

    @Schema(description = "区县，精确匹配（下拉选，值固定）", example = "云岩区")
    private String county;

    /** 学校名称前缀；管理端按学校查询时在 auth 侧完成筛选，避免跨服务搬回全量用户。 */
    @Schema(description = "学校名称前缀；空白 = 不限", example = "贵阳市第一中学")
    private String schoolName;

    /**
     * 问卷 id。传了它，结果只包含「这套卷的应签人」：
     * {@code status = 1} 且角色在 {@code exam_role_questionnaire} 里挂到这套卷。
     *
     * <p>用于 report 算「未提交名单」：应签（本接口）− 已交（exam 的 /inner/**）= 未交。
     * 不传时行为与老版本完全一致（不过滤 status、不关联映射表），答卷记录页的调用不受影响。
     */
    @Schema(description = "问卷 id（可选）。传了只返回该卷应签的人：status=1 且角色挂到这套卷",
            example = "1")
    private Integer questionnaireId;

    /**
     * 键集分页游标：只返回 id 大于该值的记录。
     * 与 limit 同时使用时按主键升序分页；不传或 limit 为空时保持旧的全量返回行为。
     */
    @Schema(description = "可选游标：只返回 id 大于该值的记录", example = "1000000000000000000")
    private Long afterId;

    /** 内部流式批大小上限 50000；为空时保持旧的全量返回行为。 */
    @Schema(description = "可选单批条数，最多 50000；为空时不分页", example = "5000")
    private Integer limit;
}
