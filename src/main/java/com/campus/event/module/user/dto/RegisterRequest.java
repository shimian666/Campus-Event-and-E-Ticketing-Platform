package com.campus.event.module.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 注册入参（文档 4.4.1）。
 *
 * <p>刻意不定义 role / status：注册永远是 PARTICIPANT + 1，
 * 前端就算多传也不会被绑定，从入参层面就堵掉提权。
 */
@Schema(description = "注册入参，角色与状态由服务端固定为 PARTICIPANT 与 1")
@Data
public class RegisterRequest {

    @NotBlank(message = "登录账号不能为空")
    @Size(min = 4, max = 32, message = "登录账号长度需在 4—32 位之间")
    @Schema(description = "登录账号，长度 4—32 位", example = "participant01")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6—32 位之间")
    @Schema(description = "登录密码，长度 6—32 位")
    private String password;

    @Size(max = 64, message = "真实姓名不能超过 64 个字符")
    @Schema(description = "真实姓名，可空，最长 64 个字符")
    private String realName;

    /** 可空；Service 会把空串规整成 null，避免撞 uk_user_student_no */
    @Size(max = 32, message = "学号不能超过 32 个字符")
    @Schema(description = "学号，可空，空串会被规整成 null，最长 32 个字符", example = "2023010101")
    private String studentNo;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    @Schema(description = "手机号，可空，11 位大陆号码", example = "13800000000")
    private String phone;

    @Email(message = "邮箱格式不正确")
    @Size(max = 128, message = "邮箱不能超过 128 个字符")
    @Schema(description = "邮箱，可空，最长 128 个字符", example = "student@campus.edu.cn")
    private String email;
}
