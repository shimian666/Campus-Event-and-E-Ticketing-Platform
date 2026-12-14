package com.campus.event.module.order.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细快照（order_item），只读不参与金额重算。
 */
@Data
public class OrderItemVO {

    private Long id;

    private Long ticketId;

    private String ticketName;

    private Integer quantity;

    private BigDecimal unitPrice;

    private BigDecimal subtotal;
}
