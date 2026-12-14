package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 创建订单请求（POST /api/orders，文档 10.4.1）。
 * <p>
 * 只有两个字段，因为「买什么」由 (场次, 票种) 唯一确定，数量恒为 1（CHECK 约束钉死）。
 * 金额不接受前端传入——价格一律以 ticket_type.price 为准，这是防改价的第一道。
 */
@Data
@Schema(description = "创建订单请求")
public class CreateOrderReq {

    @NotNull(message = "场次 id 不能为空")
    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @NotNull(message = "票种 id 不能为空")
    @Schema(description = "票种 id", example = "52")
    private Long ticketTypeId;
}
