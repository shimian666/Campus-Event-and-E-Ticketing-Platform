package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报名成功的返回体（文档 9.4.1 的成功示例）。
 *
 * <p>这是唯一会带出 ticketCode 的「报名」响应：前端拿到后直接渲染成功页，
 * 二维码图片仍然走 /api/registrations/{id}/qrcode。
 */
@Data
public class RegistrationCreatedVO {

    private Long id;

    private String registrationNo;

    private String ticketCode;

    private Long eventId;

    private String eventTitle;

    private Long sessionId;

    private String sessionTitle;

    private LocalDateTime sessionStartTime;

    private Long ticketTypeId;

    private String ticketTypeName;

    private BigDecimal amount;

    private RegistrationStatus status;

    private LocalDateTime createdAt;
}
