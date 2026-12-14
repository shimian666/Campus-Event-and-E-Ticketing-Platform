package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 下单成功的返回体（文档 10.4.1 的成功示例）。
 *
 * <p>serverTime 与 expireTime 一起下发，前端倒计时用两者之差，
 * 不依赖客户端时钟——客户端时间不准时倒计时会提前或延后关单。
 */
@Data
public class OrderCreatedVO {

    private Long id;

    private String orderNo;

    private Long eventId;

    private String eventTitle;

    private Long sessionId;

    private Long ticketTypeId;

    private String ticketTypeName;

    private BigDecimal amount;

    private OrderStatus status;

    private LocalDateTime expireTime;

    private LocalDateTime serverTime;
}
