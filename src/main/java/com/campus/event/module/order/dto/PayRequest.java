package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 模拟支付入参（文档 10.4.2 的 POST /api/orders/{id}/pay）。
 *
 * <p>amount 必须由前端回传并在这里比对订单金额：
 * 少了这一步，「支付 0.01 元买到 68 元票」只是一次请求改包的事（文档 60005）。
 */
@Data
@Schema(description = "模拟支付入参")
public class PayRequest {

    @NotNull(message = "支付金额不能为空")
    @DecimalMin(value = "0.00", message = "支付金额不能为负数")
    @Digits(integer = 8, fraction = 2, message = "支付金额格式不正确，最多两位小数")
    @Schema(description = "支付金额，单位元，需与订单金额一致", example = "120.00")
    private BigDecimal amount;

    /** 支付渠道，缺省 MOCK */
    @Size(max = 24, message = "支付渠道最长 24 个字符")
    @Schema(description = "支付渠道，缺省 MOCK", example = "MOCK")
    private String channel;
}
