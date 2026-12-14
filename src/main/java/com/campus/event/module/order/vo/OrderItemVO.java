package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细快照（order_item），只读不参与金额重算。
 */
@Data
@Schema(description = "订单明细快照")
public class OrderItemVO {

    @Schema(description = "订单明细 id", example = "1")
    private Long id;

    @Schema(description = "票 id", example = "1")
    private Long ticketId;

    @Schema(description = "票名称快照", example = "普通票")
    private String ticketName;

    @Schema(description = "数量", example = "1")
    private Integer quantity;

    @Schema(description = "单价快照，单位元", example = "120.00")
    private BigDecimal unitPrice;

    @Schema(description = "小计金额，单位元", example = "120.00")
    private BigDecimal subtotal;
}
