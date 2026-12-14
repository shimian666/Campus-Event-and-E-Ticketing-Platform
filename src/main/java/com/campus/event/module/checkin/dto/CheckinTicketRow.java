package com.campus.event.module.checkin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 扫码时按 ticket_code 查到的那一条报名（模块内部行对象，不出 Service）。
 * <p>
 * 只取判定所需的列，外加给成功页展示的持票人/票种/场次名：
 * 判定顺序是「码 → 状态 → 场次 → 时间窗 → 是否已签」，五步都用这里的字段，
 * 所以一次查询就要把它们全部带出来，避免判定途中有二次查库导致并发窗口变大。
 */
@Data
public class CheckinTicketRow {

    // ---------- registration ----------
    private Long registrationId;
    /** 报名单号，写进 audit_log.detail 便于对账 */
    private String registrationNo;
    private String ticketCode;
    private String status;
    private LocalDateTime checkInTime;
    private Long eventId;
    private Long sessionId;
    private Long ticketId;

    // ---------- 展示用（成功提示卡） ----------
    private String holderName;
    private String ticketTypeName;
    private String sessionTitle;

    // ---------- event_info ----------
    /** ORGANIZER 只能核验自己活动下的票 */
    private Long organizerId;

    // ---------- event_session ----------
    private LocalDateTime startTime;
    private LocalDateTime endTime;
}
