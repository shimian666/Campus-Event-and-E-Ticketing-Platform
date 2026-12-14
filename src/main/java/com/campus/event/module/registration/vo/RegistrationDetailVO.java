package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报名详情（文档 9.4.1 第 3 条 GET /api/registrations/{id}）。
 *
 * <p>同一个对象既承担权限判定（userId 与 organizerId 决定「本人 / 组织者 / ADMIN」），
 * 也直接作为详情响应出参；这些字段本来就是持票人自己的数据，不需要额外裁剪。
 */
@Data
public class RegistrationDetailVO {

    private Long id;

    private String registrationNo;

    private String ticketCode;

    private Long userId;

    private Long eventId;

    private String eventTitle;

    private String coverUrl;

    private Long organizerId;

    private String eventNotice;

    private Long sessionId;

    private String sessionTitle;

    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** OPEN / CLOSED / FINISHED */
    private String sessionStatus;

    private Long ticketId;

    private String ticketTypeName;

    /** FREE / PAID / REALNAME */
    private String ticketType;

    private Integer refundable;

    private BigDecimal amount;

    private RegistrationStatus status;

    private LocalDateTime checkInTime;

    private LocalDateTime cancelledAt;

    private LocalDateTime createdAt;

    private boolean canCancel;

    private boolean canCheckIn;
}
