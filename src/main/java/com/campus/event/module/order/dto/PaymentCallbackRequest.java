package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 支付回调入参（文档 10.4.3 的 POST /api/payments/callback）。
 *
 * <p>字段按「模拟第三方网关」的形态设计：orderNo 定位订单，paymentNo 与
 * idempotencyKey 由网关侧生成，amount 用来核对金额，success 表示支付结果。
 * sign 目前只做透传记录，不验签（接真实网关时在这一层补）。
 */
@Data
@Schema(description = "支付回调入参")
public class PaymentCallbackRequest {

    @NotBlank(message = "订单号不能为空")
    @Size(max = 32, message = "订单号最长 32 个字符")
    @Schema(description = "订单号，用于定位订单", example = "OD20261220000001")
    private String orderNo;

    @NotBlank(message = "支付流水号不能为空")
    @Size(max = 64, message = "支付流水号最长 64 个字符")
    @Schema(description = "网关侧生成的支付流水号", example = "PAY20261220000001")
    private String paymentNo;

    @NotBlank(message = "幂等键不能为空")
    @Size(max = 64, message = "幂等键最长 64 个字符")
    @Schema(description = "幂等键，网关侧生成，重复投递时保持不变", example = "3f2b1c4d-0000-0000-0000-000000000000")
    private String idempotencyKey;

    @NotNull(message = "支付金额不能为空")
    @DecimalMin(value = "0.00", message = "支付金额不能为负数")
    @Digits(integer = 8, fraction = 2, message = "支付金额格式不正确，最多两位小数")
    @Schema(description = "支付金额，单位元，需与订单金额一致", example = "120.00")
    private BigDecimal amount;

    @NotNull(message = "支付结果不能为空")
    @Schema(description = "支付结果，true 表示成功", example = "true")
    private Boolean success;

    @Size(max = 24, message = "支付渠道最长 24 个字符")
    @Schema(description = "支付渠道", example = "MOCK")
    private String channel;

    @Size(max = 128, message = "签名最长 128 个字符")
    @Schema(description = "网关签名，当前仅透传记录不验签", example = "9f8e7d6c5b4a39281706f5e4d3c2b1a0")
    private String sign;
}
