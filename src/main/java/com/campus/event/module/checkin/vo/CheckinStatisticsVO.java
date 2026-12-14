package com.campus.event.module.checkin.vo;

import lombok.Data;

import java.util.List;

/**
 * 到场统计（文档 11.4.3）。
 *
 * <p>字段名与文档一致：到场率叫 attendanceRate（M10 的组织者概览用 attendRate），
 * 两个接口各自对齐自己那一节的示例，不强行统一。
 */
@Data
public class CheckinStatisticsVO {

    private Long eventId;

    private String eventTitle;

    /** 有效报名数：REGISTERED + CHECKED_IN */
    private long registrationCount;

    private long checkInCount;

    /** 到场率，两位小数字符串，分母为 0 时 "0.00" */
    private String attendanceRate;

    private long cancelledCount;

    private long refundedCount;

    private List<CheckinSessionStatVO> bySession;

    private List<CheckinTicketTypeStatVO> byTicketType;
}
