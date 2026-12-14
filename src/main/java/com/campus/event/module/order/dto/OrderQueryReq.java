package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 我的订单查询参数（GET /api/orders/my，文档 10.3）。
 * <p>
 * status 为空表示全部；非法值由 Service 严格解析抛 10001，不静默当作「不筛选」——
 * 否则前端拼错参数会看到全量数据，还以为过滤生效了。
 */
@Data
@Schema(description = "我的订单查询参数")
public class OrderQueryReq {

    @Schema(description = "订单状态：PENDING / PAID / CANCELLED / REFUNDED / EXPIRED，缺省全部", example = "PENDING")
    private String status;

    @Schema(description = "页码，从 1 开始", example = "1")
    private Integer page;

    @Schema(description = "每页条数，上限 100", example = "10")
    private Integer size;
}
