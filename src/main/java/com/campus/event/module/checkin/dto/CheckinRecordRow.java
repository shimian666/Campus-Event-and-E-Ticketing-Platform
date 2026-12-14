package com.campus.event.module.checkin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 核验记录行对象（查询用，模块内部）。
 * <p>
 * 比 check_in_record 多带活动/场次名与核验人姓名：
 * 核验台翻记录时，「谁在哪个活动把这个码扫成了什么」必须一屏能看懂。
 * 失败记录的 registration_id 为 NULL，所以 holderName 也可能为空——这不是脏数据，是设计。
 */
@Data
public class CheckinRecordRow {

    private Long id;
    private String ticketCode;
    private Long registrationId;
    private Long sessionId;
    private Long checkerId;
    private String result;
    private String message;
    private String deviceInfo;
    private LocalDateTime createdAt;

    // ---------- 只读联查 ----------
    private Long eventId;
    private String eventTitle;
    private String sessionTitle;
    private String checkerName;
    /** 持票人姓名（仅成功记录有，失败记录为 null） */
    private String holderName;
}
