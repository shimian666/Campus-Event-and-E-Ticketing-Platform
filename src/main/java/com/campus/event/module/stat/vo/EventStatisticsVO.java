package com.campus.event.module.stat.vo;

import lombok.Data;

import java.util.List;

/**
 * GET /api/organizer/events/{id}/statistics 的响应体。
 *
 * <p>字段命名沿用 11.4.3 到场统计与本模块 13.4.1 概览的既有写法（registrationCount / checkInCount /
 * attendRate），前端两处置信同一套名字，不再为这个接口另起一套。
 */
@Data
public class EventStatisticsVO {

    private Long eventId;

    private String eventTitle;

    private long registrationCount;

    private long checkInCount;

    /** 到场率，两位小数字符串，分母为 0 时 "0.00" */
    private String attendRate;

    private long cancelledCount;

    private long refundedCount;

    private List<SessionStatVO> bySession;

    private List<TicketTypeStatVO> byTicketType;
}
