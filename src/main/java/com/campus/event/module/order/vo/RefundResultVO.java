package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款结果（文档 10.4.5）。金额取订单成交价，不取票种现价。
 */
@Data
@Schema(description = "退款结果")
public class RefundResultVO {

    @Schema(description = "订单 id", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "OD20261220000001")
    private String orderNo;

    @Schema(description = "退款后的订单状态", example = "REFUNDED")
    private OrderStatus status;

    @Schema(description = "退款金额，单位元，取订单成交价", example = "120.00")
    private BigDecimal refundAmount;

    @Schema(description = "报名 id", example = "1")
    private Long registrationId;

    @Schema(description = "退款后的报名状态", example = "REFUNDED")
    private RegistrationStatus registrationStatus;

    @Schema(description = "退款完成时间", example = "2026-12-20 19:00:00")
    private LocalDateTime refundedAt;
}
