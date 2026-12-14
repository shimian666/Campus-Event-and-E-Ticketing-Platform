package com.campus.event.module.registration.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提交报名入参（文档 9.4.1 的 POST /api/registrations）。
 *
 * <p>realName / studentNo 只在实名票（REALNAME）时必填，属于跨字段规则，
 * 放在 Service 校验而不是这里加 @NotBlank——免费票不传也必须能报名。
 * 两者只用于与账号资料比对，不落 registration 表（表里没有这两列）。
 */
@Data
public class RegistrationCreateRequest {

    @NotNull(message = "场次不能为空")
    private Long sessionId;

    @NotNull(message = "票种不能为空")
    private Long ticketTypeId;

    @Size(max = 64, message = "姓名最长 64 个字符")
    private String realName;

    @Size(max = 32, message = "学号最长 32 个字符")
    private String studentNo;
}
