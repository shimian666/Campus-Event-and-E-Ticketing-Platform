package com.campus.event.module.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 修改密码入参：必须带原密码，校验不过返回 20008。
 */
@Schema(description = "修改密码入参，必须带原密码，校验不过返回 20008")
@Data
public class ChangePasswordRequest {

    @NotBlank(message = "原密码不能为空")
    @Schema(description = "原密码，用于校验身份")
    private String oldPassword;

    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 32, message = "新密码长度需在 6—32 位之间")
    @Schema(description = "新密码，长度 6—32 位")
    private String newPassword;
}
