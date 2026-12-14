package com.campus.event.module.order.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细行（order_item 投影）。
 * <p>
 * ticketName / unitPrice / subtotal 全部来自明细表的**成交快照**，不 join 票种表现价：
 * 票种改名或调价后，历史订单必须原样显示当时的成交信息，否则退款金额会算错。
 */
@Data
public class OrderItemRow {

    private Long id;
    private Long ticketId;
    private String ticketName;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
}
