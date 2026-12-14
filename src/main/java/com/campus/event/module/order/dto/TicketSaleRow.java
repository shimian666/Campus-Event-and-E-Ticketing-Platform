package com.campus.event.module.order.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 下单前置校验用的一次性取数：票种 + 场次 + 活动（文档 10.4.1 的校验表）。
 * <p>
 * 为什么一次 JOIN 取全，而不是分三次查 ticket_type / event_session / event_info：
 * 三次查询之间活动可能被下架、场次可能被关闭，校验结论会自相矛盾；
 * 一次取数至少保证「这批校验看到的是同一个快照」。
 */
@Data
public class TicketSaleRow {

    // ---------- 票种 ticket_type ----------
    private Long ticketTypeId;
    private Long eventId;
    private Long sessionId;
    private String ticketName;
    /** FREE / PAID / REALNAME：只有 PAID 能下单 */
    private String ticketType;
    private BigDecimal price;
    private Integer totalStock;
    private Integer availableStock;
    private LocalDateTime saleStart;
    private LocalDateTime saleEnd;
    /** ON_SALE / SOLD_OUT / OFFLINE */
    private String ticketStatus;
    /** 1 可退 / 0 不可退，退款判定要用 */
    private Integer refundable;

    // ---------- 场次 event_session ----------
    /** OPEN / CLOSED / FINISHED */
    private String sessionStatus;
    private String sessionTitle;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer capacity;
    private Integer booked;

    // ---------- 活动 event_info ----------
    /** DRAFT / PUBLISHED / FINISHED / CANCELLED */
    private String eventStatus;
    private String eventTitle;
    private Long organizerId;
}
