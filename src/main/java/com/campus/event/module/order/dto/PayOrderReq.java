package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 模拟支付请求（POST /api/orders/{id}/pay，文档 10.4.2）。
 * <p>
 * 为什么要传 amount：真实支付里金额是「用户看到并确认的数字」，服务端必须校验它等于订单金额，
 * 否则前端改一个数字就能 1 分钱买 VIP 票（60005 就是为此存在）。
 * 换句话说，amount 不是「告诉服务端扣多少」，而是「确认用户扣的是这个数」。
 */
@Data
@Schema(description = "模拟支付请求")
public class PayOrderReq {

    @NotNull(message = "支付金额不能为空")
    @DecimalMin(value = "0.00", message = "支付金额不能为负数")
    @Schema(description = "用户确认支付的金额，必须等于订单金额", example = "68.00")
    private BigDecimal amount;
}
