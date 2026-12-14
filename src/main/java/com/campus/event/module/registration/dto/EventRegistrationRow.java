package com.campus.event.module.registration.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动报名名单的一行（文档 9.4.7）。
 * <p>
 * 与 {@link RegistrationRow} 刻意分开：名单是「组织者视角」，需要持票人真实姓名（现场对名单）
 * 与学号，不需要 coverUrl / notice / 二维码地址；两个用途混用一个行对象，最后一定会变成
 * 「名单接口带出了不该带的字段」。
 * <p>
 * 这里带的是<b>全名与完整学号</b>，脱敏在 Service 层做（学号 2023****34），因为
 * 「谁能看到全名」是权限问题，不该交给 SQL 或前端决定。
 */
@Data
public class EventRegistrationRow {

    private Long id;
    private String registrationNo;
    private String ticketCode;
    private Long userId;

    // ---------- sys_user ----------
    private String realName;
    private String studentNo;

    // ---------- event_session / ticket_type ----------
    private Long sessionId;
    private String sessionTitle;
    private LocalDateTime startTime;
    private String ticketTypeName;

    private String status;
    private LocalDateTime checkInTime;
    private LocalDateTime createdAt;
}
