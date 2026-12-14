package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 下单入参（文档 10.4.1 的 POST /api/orders）。
 *
 * <p>只收场次与票种两个 id：金额一律由服务端按票种现价算，
 * 前端传金额就等于把定价权交给了客户端。
 */
@Data
@Schema(description = "下单入参")
public class OrderCreateRequest {

    @NotNull(message = "场次不能为空")
    @Schema(description = "下单的场次 id", example = "1")
    private Long sessionId;

    @NotNull(message = "票种不能为空")
    @Schema(description = "下单的票种 id", example = "1")
    private Long ticketTypeId;
}
