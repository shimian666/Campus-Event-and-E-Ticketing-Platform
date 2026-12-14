package com.campus.event.module.order.dto;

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
public class PaymentCallbackRequest {

    @NotBlank(message = "订单号不能为空")
    @Size(max = 32, message = "订单号最长 32 个字符")
    private String orderNo;

    @NotBlank(message = "支付流水号不能为空")
    @Size(max = 64, message = "支付流水号最长 64 个字符")
    private String paymentNo;

    @NotBlank(message = "幂等键不能为空")
    @Size(max = 64, message = "幂等键最长 64 个字符")
    private String idempotencyKey;

    @NotNull(message = "支付金额不能为空")
    private BigDecimal amount;

    @NotNull(message = "支付结果不能为空")
    private Boolean success;

    @Size(max = 24, message = "支付渠道最长 24 个字符")
    private String channel;

    @Size(max = 128, message = "签名最长 128 个字符")
    private String sign;
}
