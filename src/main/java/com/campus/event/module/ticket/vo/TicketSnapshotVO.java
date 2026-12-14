package com.campus.event.module.ticket.vo;

import com.campus.event.module.ticket.enums.TicketTypeKind;

import java.math.BigDecimal;

/**
 * 票种快照，供 M6 报名、M7 下单在「校验通过后」拿到票面事实。
 *
 * <p>为什么不直接把 TicketType 实体交出去：文档 2.4.4 规定 Entity 不出 Service，
 * 而 M6/M7 需要的是 type（决定走哪条链路）、price（算订单金额）、refundable（退票校验）
 * 与 eventId（写报名冗余列），这四项正好是快照的全部字段。
 *
 * <p>不可变：调用方拿到后不应也不需要回写库存，库存只能走 decreaseStock / increaseStock。
 */
public record TicketSnapshotVO(Long id,
                               Long eventId,
                               Long sessionId,
                               String name,
                               TicketTypeKind type,
                               BigDecimal price,
                               boolean refundable,
                               int availableStock) {
}
