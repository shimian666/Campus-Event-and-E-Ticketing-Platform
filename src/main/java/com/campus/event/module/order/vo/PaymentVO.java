package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.PaymentStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付流水（payment_record），订单详情与 /payments 接口共用。
 */
@Data
public class PaymentVO {

    private Long id;

    private String paymentNo;

    private BigDecimal amount;

    private String channel;

    private PaymentStatus status;

    private String failReason;

    private LocalDateTime paidAt;

    private LocalDateTime createdAt;
}
