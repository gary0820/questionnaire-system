package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 重置答卷者密码的入参。
 *
 * <p>为什么不塞进 {@link ExamUserSaveDTO}：编辑资料与重置密码是两件事。
 * 编辑不碰密码（库里可能是已经升级过的 BCrypt 密文），重置只碰密码。
 * 混在一起迟早出现"改个姓名顺手把密码覆盖成明文"的事故。
 */
@Data
@Schema(description = "重置答卷者密码的入参")
public class ExamUserPasswordRequestDTO {

    /** 明文新密码：入库仍是明文，首次登录成功后由登录逻辑升级为 BCrypt（懒加密） */
    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6~32 位之间")
    @Schema(description = "新密码明文，6~32 位", example = "123456")
    private String password;
}
