package com.campus.event.module.order.enums;

/**
 * payment_record.status 的取值，对应需求文档 16.6 的支付流水状态机。
 *
 * <p>一条订单可以有多条 PENDING / FAILED 的重试流水，
 * 但最多只能有一条 SUCCESS（uk_pay_active_order 把 SUCCESS 与 REFUNDED 都算作占位），
 * 退款是把那条 SUCCESS 改成 REFUNDED，而不是新插一条。
 */
public enum PaymentStatus {

    /** 已发起、未确认，模拟支付链路里只在异常分支出现 */
    PENDING,

    /** 支付成功，此时订单回填 PAID */
    SUCCESS,

    /** 支付失败，订单继续停留在 PENDING，用户可重试 */
    FAILED,

    /** 已退款，active_order 生成列仍占位，因此不能新插一条 REFUNDED */
    REFUNDED
}
