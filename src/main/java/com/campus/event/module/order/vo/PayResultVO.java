package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模拟支付结果（文档 10.4.2 的成功示例）。
 *
 * <p>支付接口同时返回订单与报名：前端拿到 ticketCode 后可以直接跳「我的票夹」，
 * 不需要再发一次详情请求。
 */
@Data
@Schema(description = "模拟支付结果")
public class PayResultVO {

    @Schema(description = "订单 id", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "OD20261220000001")
    private String orderNo;

    @Schema(description = "订单状态：PENDING / PAID / CANCELLED / REFUNDED / EXPIRED", example = "PAID")
    private OrderStatus status;

    @Schema(description = "支付成功时间", example = "2026-12-20 19:00:00")
    private LocalDateTime payTime;

    @Schema(description = "支付流水号", example = "PAY20261220000001")
    private String paymentNo;

    @Schema(description = "支付成功后回带的报名摘要")
    private PaidRegistrationVO registration;
}
