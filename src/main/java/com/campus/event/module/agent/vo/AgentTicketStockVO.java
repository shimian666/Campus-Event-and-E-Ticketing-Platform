package com.campus.event.module.agent.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 场次余量里的票种（文档 14.5.3 的 ticketTypes 元素）。
 * reason 只在不可售时有值，用来解释「为什么点了不能报」。
 */
@Data
public class AgentTicketStockVO {

    private Long ticketTypeId;

    private String name;

    private String type;

    private BigDecimal price;

    private Integer availableStock;

    private boolean onSale;

    private String reason;
}
