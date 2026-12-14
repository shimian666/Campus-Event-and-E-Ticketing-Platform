package com.campus.event.module.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 登录入参（文档 4.4.2）。
 */
@Data
public class LoginRequest {

    @NotBlank(message = "登录账号不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;
}
