package com.campus.event.module.notice.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待发开场提醒的一条报名（M9 定时任务扫描结果）。
 * <p>
 * 只带拼通知文案必需的字段：接收人、活动、场次、开场时间。
 * 不返回 Registration 实体——M9 不依赖 M6 的实体，这是模块边界（文档 2.6）。
 */
@Data
public class ReminderTargetRow {

    /** registration.id，仅用于日志定位，不落 notice */
    private Long registrationId;
    private Long userId;
    private Long eventId;
    private String eventTitle;
    private String sessionTitle;
    private LocalDateTime startTime;
}
