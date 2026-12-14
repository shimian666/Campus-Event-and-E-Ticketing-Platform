package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 订单明细行（详情页的「买的是什么」）。
 * <p>
 * 金额全部是字符串：JSON 里 {@code 68.00} 用 double 传给前端会变成 {@code 68}，
 * 更糟的是 {@code 0.1 + 0.2} 这类误差会在「合计」一栏被用户看见（文档 3.7）。
 */
@Data
@Schema(description = "订单明细行")
public class OrderItemLineVO {

    @Schema(description = "票种 id", example = "52")
    private Long ticketTypeId;

    @Schema(description = "票种名称（成交时的快照）", example = "VIP 票")
    private String ticketName;

    @Schema(description = "成交单价", example = "68.00")
    private String unitPrice;

    @Schema(description = "数量，恒为 1", example = "1")
    private Integer quantity;

    @Schema(description = "小计", example = "68.00")
    private String subtotal;
}
