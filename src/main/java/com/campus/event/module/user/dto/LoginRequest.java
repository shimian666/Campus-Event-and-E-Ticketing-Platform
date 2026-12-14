package com.campus.event.module.user.dto;

import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 登录入参（文档 4.4.2）。
 */
@Schema(description = "登录入参")
@Data
public class LoginRequest {

    @NotBlank(message = "登录账号不能为空")
    @Schema(description = "登录账号，长度 4—32 位")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Schema(description = "登录密码，长度 6—32 位")
    private String password;
}
