package com.campus.event.module.order.enums;

/**
 * 支付流水状态（文档 16.6）。
 * <p>
 * <pre>
 * PENDING ──► SUCCESS ──► REFUNDED
 *         └─► FAILED（终态，但允许同一订单再发一条新流水重试）
 * </pre>
 * 关键约束在数据库层：{@code active_order} 生成列在 SUCCESS / REFUNDED 时取 order_id，
 * 配合 {@code uk_pay_active_order} 保证「一笔订单最多一条真正扣到钱的流水」。
 * <p>
 * 因此退款是「把原 SUCCESS 改成 REFUNDED」，不是插一条新的 REFUNDED——
 * 新插会直接撞 uk_pay_active_order（文档 10.4.5 特别标注的坑）。
 */
public enum PaymentStatus {

    /** 已发起、未确认（真实网关下会停留几秒，模拟支付里瞬间流转） */
    PENDING,
    /** 支付成功，paid_at 有值 */
    SUCCESS,
    /** 支付失败，fail_reason 说明原因；不占 active_order，可重试 */
    FAILED,
    /** 已退款（从 SUCCESS 改过来的，不是新记录） */
    REFUNDED
}
