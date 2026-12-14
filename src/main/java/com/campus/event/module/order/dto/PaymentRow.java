package com.campus.event.module.order.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付流水行（payment_record 投影）。
 * <p>
 * 一笔订单可能有多条：失败重试会留下 FAILED，成功后只有一条 SUCCESS
 * （{@code uk_pay_active_order} 保证）。退款时该条被改成 REFUNDED，不新增记录。
 */
@Data
public class PaymentRow {

    private Long id;
    /** 所属订单：回调去重时要把订单 id 回给网关（「这条消息属于哪一单」） */
    private Long orderId;
    private String paymentNo;
    private String idempotencyKey;
    private BigDecimal amount;
    private String channel;
    /** PENDING / SUCCESS / FAILED / REFUNDED */
    private String status;
    private String failReason;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
}
