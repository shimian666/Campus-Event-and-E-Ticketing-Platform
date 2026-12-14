package com.campus.event.module.ticket.enums;

/**
 * 票种状态，对应 schema.sql 的 {@code ticket_type.status}。
 *
 * <p>它只用于展示与拦截「已下架」，不是「还有没有票」的判据：
 * 真正的余量永远看 {@code available_stock}（文档 8.1），并发下 status 可能滞后。
 */
public enum TicketStatus {

    /** 在售：不代表有余票，还要看 available_stock 与售卖窗口 */
    ON_SALE,

    /** 售罄：由扣减与调库存后自动维护，不允许手工设置 */
    SOLD_OUT,

    /** 已下架：受理中的报名被拒绝，已报名的人不受影响 */
    OFFLINE
}
