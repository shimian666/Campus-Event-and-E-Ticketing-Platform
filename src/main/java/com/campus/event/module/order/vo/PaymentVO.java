package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 支付流水项（订单详情与 GET /api/orders/{id}/payments）。
 * <p>
 * 失败流水也会出现在这里，且带 failReason——「为什么我付了三次」这种客服问题，
 * 只有把失败记录一并展示才解释得清。
 */
@Data
@Schema(description = "支付流水")
public class PaymentVO {

    @Schema(description = "流水 id", example = "301")
    private Long id;

    @Schema(description = "流水号", example = "P20261213205231001")
    private String paymentNo;

    @Schema(description = "渠道", example = "MOCK")
    private String channel;

    @Schema(description = "金额，两位小数字符串", example = "68.00")
    private String amount;

    @Schema(description = "流水状态 PENDING / SUCCESS / FAILED / REFUNDED", example = "SUCCESS")
    private String status;

    @Schema(description = "支付时间", example = "2026-12-13 20:52:31")
    private String paidAt;

    @Schema(description = "创建时间", example = "2026-12-13 20:52:30")
    private String createdAt;

    @Schema(description = "失败原因，仅 FAILED 有值")
    private String failReason;
}
