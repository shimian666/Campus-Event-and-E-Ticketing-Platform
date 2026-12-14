package com.campus.event.module.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改本人资料（文档 4.4.3 的 PUT /api/users/me）。
 *
 * <p>只开放 realName、phone、email 三项；username、studentNo、role、status
 * 不在 DTO 里出现，传入也绑不上，天然满足「服务端只信 JWT」。
 */
@Data
public class UpdateProfileRequest {

    @Size(max = 64, message = "真实姓名不能超过 64 个字符")
    private String realName;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Email(message = "邮箱格式不正确")
    @Size(max = 128, message = "邮箱不能超过 128 个字符")
    private String email;
}
