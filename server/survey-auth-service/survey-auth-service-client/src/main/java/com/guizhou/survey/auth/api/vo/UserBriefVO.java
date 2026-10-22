package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 答卷者档案摘要 —— auth 服务对外暴露的最小身份信息集。
 *
 * <p>只出六个字段，是刻意收窄的：调用方（report）要把 answer 行里的 userId
 * 换成「这是谁、哪个学校、哪个区县」，用于报表按学校/区县下钻。
 * 出参一旦带上 roleId、status、createTime，每份答卷（几万行）都要多传
 * 几十字节，而报表一行都不看 —— 批量接口的体积是"行数 × 字段数"，省不得。
 *
 * <p>⛔ 永远不会有 password：哪怕是 BCrypt 哈希，出现在跨服务契约里也是安全事故。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "答卷者档案摘要：id / 账号 / 姓名 / 学校 / 市 / 区县")
public class UserBriefVO {

    /** exam_user.id，也就是 answer.user_id 指向的那个值 */
    @Schema(description = "答卷者主键，即 answer.user_id 指向的那个值")
    private Long id;

    /** 登录账号：学号 / 教师编号 / 学校账号 */
    @Schema(description = "登录账号（学号/教师编号/学校账号）")
    private String username;

    /** 姓名；可能是 null（导入时允许只给账号） */
    @Schema(description = "姓名；可能为 null（导入时允许只给账号）")
    private String realName;

    /** 学校名称；报表按它做学校维度下钻 */
    @Schema(description = "学校名称；报表按它做学校维度下钻")
    private String schoolName;

    /** 市/州；统计维度 */
    @Schema(description = "市/州；统计维度")
    private String city;

    /** 区县；统计维度 */
    @Schema(description = "区县；统计维度")
    private String county;
}
