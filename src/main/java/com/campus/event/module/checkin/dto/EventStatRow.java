package com.campus.event.module.checkin.dto;

import lombok.Data;

/**
 * 活动级到场统计（一条 SQL 聚合，文档 11.4.3 示例）。
 * <p>
 * 口径与文档 13.6 一致：报名数 = REGISTERED + CHECKED_IN；签到数 = CHECKED_IN；
 * 取消/退票单独计数，不参与到场率分母。
 * <p>
 * 用 event_info LEFT JOIN registration 而不是先查活动再查报名：
 * 报名为 0 的活动也要返回一行全 0，否则前端拿不到活动标题、只能显示空白。
 */
@Data
public class EventStatRow {

    private Long id;
    private String title;
    /** ORGANIZER 归属校验用 */
    private Long organizerId;

    private Long registrationCount;
    private Long checkInCount;
    private Long cancelledCount;
    private Long refundedCount;
}
