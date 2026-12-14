package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 支付结果回调（POST /api/payments/callback，文档 10.4.3）。
 * <p>
 * 这是**模拟第三方网关**的报文，字段名与真实网关保持同构：
 * orderNo 找单、paymentNo 定位流水、idempotencyKey 去重、amount 校验、success 表达结果、sign 签名。
 * <p>
 * 本项目不验签（{@code sign} 只为演示字段完整性），但真实接入时必须验：
 * 回调入口是内网/网关放行的，签名是唯一能证明「这条消息真的来自支付方」的东西。
 */
@Data
@Schema(description = "支付结果回调")
public class PaymentCallbackReq {

    @NotBlank(message = "订单号不能为空")
    @Size(max = 32, message = "订单号长度不能超过 32")
    @Schema(description = "订单号", example = "O20261213220077")
    private String orderNo;

    @NotBlank(message = "支付流水号不能为空")
    @Size(max = 64, message = "支付流水号长度不能超过 64")
    @Schema(description = "支付流水号", example = "P20261213205231001")
    private String paymentNo;

    @NotBlank(message = "幂等键不能为空")
    @Size(max = 64, message = "幂等键长度不能超过 64")
    @Schema(description = "回调幂等键，同一笔回调重复投递时不变", example = "cb-9f1c2d3e-4a5b-6c7d-8e9f")
    private String idempotencyKey;

    @NotNull(message = "支付金额不能为空")
    @Schema(description = "支付金额，必须等于订单金额", example = "68.00")
    private BigDecimal amount;

    @NotNull(message = "支付结果不能为空")
    @Schema(description = "true 成功 / false 失败", example = "true")
    private Boolean success;

    @Size(max = 24, message = "渠道长度不能超过 24")
    @Schema(description = "支付渠道，缺省 MOCK", example = "MOCK")
    private String channel;

    @Size(max = 255, message = "签名字段过长")
    @Schema(description = "签名，本项目不校验，仅为报文完整性保留", example = "模拟签名")
    private String sign;

    @Size(max = 255, message = "失败原因过长")
    @Schema(description = "失败原因，success=false 时写入 payment_record.fail_reason")
    private String failReason;
}
