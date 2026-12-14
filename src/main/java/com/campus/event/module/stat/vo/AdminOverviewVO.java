package com.campus.event.module.stat.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * GET /api/admin/overview 的响应体（文档 13.2：用户数、活动数、报名数、支付总额）。
 *
 * <p>eventCount 与组织者概览同型，前端可以复用同一个图表组件。
 */
@Data
public class AdminOverviewVO {

    private UserCountVO userCount;

    private EventCountVO eventCount;

    private long registrationCount;

    private long checkInCount;

    /** 支付总额，BigDecimal 由 JacksonConfig 统一序列化成两位小数字符串 */
    private BigDecimal paidAmount;
}
