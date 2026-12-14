package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付流水（payment_record），订单详情与 /payments 接口共用。
 */
@Data
@Schema(description = "支付流水")
public class PaymentVO {

    @Schema(description = "支付流水 id", example = "1")
    private Long id;

    @Schema(description = "支付流水号", example = "PAY20261220000001")
    private String paymentNo;

    @Schema(description = "支付金额，单位元", example = "120.00")
    private BigDecimal amount;

    @Schema(description = "支付渠道", example = "MOCK")
    private String channel;

    @Schema(description = "支付流水状态：PENDING / SUCCESS / FAILED", example = "SUCCESS")
    private PaymentStatus status;

    @Schema(description = "失败原因，成功时为空", example = "余额不足")
    private String failReason;

    @Schema(description = "支付成功时间，未成功为空", example = "2026-12-20 19:00:00")
    private LocalDateTime paidAt;

    @Schema(description = "流水创建时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;
}
