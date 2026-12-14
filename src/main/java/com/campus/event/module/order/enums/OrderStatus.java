package com.campus.event.module.order.enums;

/**
 * ticket_order.status 的取值，对应需求文档 16.5 的订单状态机。
 *
 * <p>合法流转只有三条出口：PENDING → PAID / CANCELLED / EXPIRED，PAID → REFUNDED。
 * 所有变更都用条件更新（WHERE status = 上一状态），影响 0 行即非法流转，
 * 终态（PAID 之后未退款、CANCELLED、EXPIRED、REFUNDED）不再回到 PENDING。
 */
public enum OrderStatus {

    /** 待支付，已占库存与名额，等 expire_time 到点关单 */
    PENDING,

    /** 已支付，registration_id 已回填 */
    PAID,

    /** 用户或管理员取消，库存与名额已回补 */
    CANCELLED,

    /** 已退款，订单、报名、支付流水同时为终态 */
    REFUNDED,

    /** 超时由 OrderExpireTask 关闭，库存与名额已回补 */
    EXPIRED
}
