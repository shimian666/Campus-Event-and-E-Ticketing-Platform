package com.campus.event.module.checkin.vo;

import lombok.Data;

/**
 * 到场统计的场次分布（文档 11.4.3 的 bySession）。
 *
 * <p>capacity 与 booked 并列给出：两者差额是「已下单未支付」，
 * 与报名数不相等是正常现象，页面标注口径即可（文档 17.4 已知限制）。
 */
@Data
public class CheckinSessionStatVO {

    private Long sessionId;

    private String title;

    private int capacity;

    private int booked;

    private long registrationCount;

    private long checkInCount;

    /** 两位小数字符串，分母为 0 时 "0.00" */
    private String attendanceRate;
}
