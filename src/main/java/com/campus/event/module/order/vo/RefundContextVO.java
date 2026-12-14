package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款判定所需的全部事实，一次查询取齐（文档 10.4.5 的校验表）。
 *
 * <p>不逐项去问 M6 的接口：退款的六个条件必须读同一时刻的快照，
 * 分成六次查询会出现「校验时还没签到、写库时已经签到」的竞态。
 */
@Data
public class RefundContextVO {

    private Long orderId;

    private String orderNo;

    private Long userId;

    private BigDecimal amount;

    private OrderStatus status;

    private Long eventId;

    private String eventTitle;

    private Long sessionId;

    private String sessionTitle;

    private LocalDateTime startTime;

    private Long ticketId;

    /** 1 可退 / 0 不可退 */
    private Integer refundable;

    private Long registrationId;

    private RegistrationStatus registrationStatus;
}
