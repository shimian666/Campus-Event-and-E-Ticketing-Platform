package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 模拟支付结果（POST /api/orders/{id}/pay，文档 10.4.2）。
 * <p>
 * 一次调用里串起了真实支付的两步（发起流水 → 确认成功），但响应结构与真实网关回调后的
 * 状态一致，前端可以按「支付完成」直接跳票夹。
 */
@Data
@Schema(description = "支付结果")
public class PayResultVO {

    @Schema(description = "订单 id", example = "77")
    private Long orderId;

    @Schema(description = "订单号", example = "O20261213220077")
    private String orderNo;

    @Schema(description = "订单状态，成功后为 PAID", example = "PAID")
    private String status;

    @Schema(description = "支付时间", example = "2026-12-13 20:52:31")
    private String payTime;

    @Schema(description = "支付流水号", example = "P20261213205231001")
    private String paymentNo;

    @Schema(description = "生成的电子票")
    private RegistrationBriefVO registration;
}
