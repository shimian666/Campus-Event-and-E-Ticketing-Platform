package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款结果（文档 10.4.5）。金额取订单成交价，不取票种现价。
 */
@Data
public class RefundResultVO {

    private Long orderId;

    private String orderNo;

    private OrderStatus status;

    private BigDecimal refundAmount;

    private Long registrationId;

    private RegistrationStatus registrationStatus;

    private LocalDateTime refundedAt;
}
