package com.campus.event.module.stat.vo;

import lombok.Data;

/**
 * 单活动按场次的分布。attendRate 由 Service 按「签到 / 报名」补算，
 * SQL 只出两个计数，避免在数据库里拼百分号字符串。
 */
@Data
public class SessionStatVO {

    private Long sessionId;

    private String title;

    private int capacity;

    private int booked;

    private long registrationCount;

    private long checkInCount;

    /** 两位小数字符串，分母为 0 时 "0.00" */
    private String attendRate;
}
