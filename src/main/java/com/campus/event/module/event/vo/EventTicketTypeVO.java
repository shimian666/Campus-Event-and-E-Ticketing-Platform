package com.campus.event.module.event.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 活动详情里挂在场次下的票种余量摘要（文档 6.4.2 的 ticketTypes 元素）。
 *
 * <p>只读投影，字段对齐 ticket_type 表；真正的库存扣减在 M5，本模块不写这张表。
 */
@Data
public class EventTicketTypeVO {

    /** 所属场次，Service 按它把票种分到 sessions 里 */
    private Long sessionId;

    private Long id;

    private String name;

    /** FREE / PAID / REALNAME 原样透出 */
    private String type;

    private BigDecimal price;

    private Integer availableStock;

    private LocalDateTime saleStart;

    private LocalDateTime saleEnd;

    private Integer refundable;

    private String status;
}
