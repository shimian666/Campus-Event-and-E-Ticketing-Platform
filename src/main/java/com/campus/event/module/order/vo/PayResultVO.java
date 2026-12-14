package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模拟支付结果（文档 10.4.2 的成功示例）。
 *
 * <p>支付接口同时返回订单与报名：前端拿到 ticketCode 后可以直接跳「我的票夹」，
 * 不需要再发一次详情请求。
 */
@Data
public class PayResultVO {

    private Long orderId;

    private String orderNo;

    private OrderStatus status;

    private LocalDateTime payTime;

    private String paymentNo;

    private PaidRegistrationVO registration;
}
