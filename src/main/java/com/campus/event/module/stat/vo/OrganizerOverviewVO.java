package com.campus.event.module.stat.vo;

import lombok.Data;

import java.util.List;

/**
 * GET /api/organizer/overview 的响应体，字段与文档 13.4.1 的示例逐字对齐。
 *
 * <p>口径提醒（文档 13.6）：registrationCount 是有效报名数，不含取消与退票；
 * 场次 booked 是占位计数，允许大于报名数，两者并列展示时页面需标注口径。
 */
@Data
public class OrganizerOverviewVO {

    private EventCountVO eventCount;

    private long registrationCount;

    private long checkInCount;

    /** 到场率，两位小数字符串，如 "79.58" */
    private String attendRate;

    private List<UpcomingSessionVO> upcomingSessions;

    private List<TrendPointVO> trend7d;
}
