package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 答卷者名单分页结果。
 *
 * <p>⚠️ 为什么不用 MyBatis-Plus 的 {@code Page<ExamUser>} 直接返回：
 * client 是契约模块，不依赖 mybatis-plus（跟刚挪走的分页插件一个道理）——
 * 出入参一旦带上框架类型，所有依赖契约的服务都被拖下水，而且 MP 升级改字段会直接打破契约。
 * 所以分页结果自己定义 {@code total + list}，这是"DTO/VO 分离、Entity 不外泄"规约的分页版。
 */
@Data
@Schema(description = "答卷者名单分页结果")
public class ExamUserPageVO {

    @Schema(description = "总条数（分页器算总页数用）")
    private Long total;

    @Schema(description = "当前页的名单行")
    private List<Item> list;

    /**
     * 名单行：一个答卷者的档案。
     *
     * <p>用内部类而不是单独文件：只被这个 VO 用，项目里 {@code ExamQuestionnaireGroupVO.Item}
     * 也是这个写法（只被一处用的类型不单独开文件）。
     *
     * <p>⛔ 没有 password 字段 —— VO 是唯一会流到前端的结构，
     * 密码列（哪怕是哈希）出现在这里就是安全事故。
     *
     * <p>⚠️ {@code @NoArgsConstructor} 不能删：XML 里那条 JOIN 查询
     * （{@code ExamUserMapper.selectPageWithRole}）由 MyBatis 反射建对象，
     * 只有全参构造器会直接抛 "no suitable constructor found"。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "名单行：一个答卷者的档案")
    public static class Item {

        @Schema(description = "答卷者 id")
        private Long id;

        @Schema(description = "登录账号（学号/教师编号/学校账号）")
        private String username;

        @Schema(description = "姓名")
        private String realName;

        @Schema(description = "学校名称")
        private String schoolName;

        @Schema(description = "市/州")
        private String city;

        @Schema(description = "区县")
        private String county;

        @Schema(description = "年级")
        private String grade;

        @Schema(description = "角色 id")
        private Integer roleId;

        @Schema(description = "角色机器码，如 teacher_junior")
        private String roleCode;

        @Schema(description = "角色中文名，如「初中教师」")
        private String roleName;

        @Schema(description = "1 启用 / 0 停用")
        private Integer status;

        @Schema(description = "导入/创建时间")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
    }
}
