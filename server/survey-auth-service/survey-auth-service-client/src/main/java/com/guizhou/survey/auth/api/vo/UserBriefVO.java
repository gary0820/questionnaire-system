package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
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
 * <p>⛔ 永远不会有 password：密码不得出现在跨服务契约里。
 */
@Data
@NoArgsConstructor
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

    /** 学校名称；仅用于展示，权限匹配使用 schoolId */
    @Schema(description = "学校名称；仅用于展示，权限匹配使用 schoolId")
    private String schoolName;

    /** 原始名单学校编码，学校权限匹配的唯一身份 */
    @Schema(description = "原始名单学校编码")
    private String schoolId;

    /** 市/州；统计维度 */
    @Schema(description = "市/州；统计维度")
    private String city;

    /** 区县；统计维度 */
    @Schema(description = "区县；统计维度")
    private String county;

    public UserBriefVO(Long id, String username, String realName, String schoolName,
                       String city, String county) {
        this(id, username, realName, schoolName, null, city, county);
    }

    public UserBriefVO(Long id, String username, String realName, String schoolName,
                       String schoolId, String city, String county) {
        this.id = id;
        this.username = username;
        this.realName = realName;
        this.schoolName = schoolName;
        this.schoolId = schoolId;
        this.city = city;
        this.county = county;
    }
}
