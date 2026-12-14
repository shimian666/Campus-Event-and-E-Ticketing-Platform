package com.campus.event.module.ticket.enums;

/**
 * 票种类型，对应 schema.sql 的 {@code ticket_type.type}。
 *
 * <p>三者的差别只在报名入口（文档 8.1），库存扣减逻辑完全一致：
 * FREE 与 REALNAME 直接走 M6 报名，PAID 必须先由 M7 下单支付。
 */
public enum TicketTypeKind {

    /** 免费票，价格必须为 0.00 */
    FREE,

    /** 付费票，必须先下单支付 */
    PAID,

    /** 实名票，报名时校验姓名与学号 */
    REALNAME
}
