package com.campus.event.module.checkin.dto;

import lombok.Data;

/**
 * 场次维度到场统计（bySession 一项）。
 * <p>
 * capacity / booked 来自 event_session（占位计数），registrationCount / checkInCount 来自 registration（有效报名）。
 * 两者口径不同：booked 含「已下单未支付」的付费票，因此 booked 可能大于 registrationCount，
 * 报表里并列展示时必须在页面标注口径，否则会被当成数据不一致（文档 13.6 末尾专门说明）。
 */
@Data
public class SessionStatRow {

    private Long sessionId;
    private String title;
    private Integer capacity;
    private Integer booked;
    private Long registrationCount;
    private Long checkInCount;
}
