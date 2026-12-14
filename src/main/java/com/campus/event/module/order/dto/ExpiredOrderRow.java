package com.campus.event.module.order.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待关单扫描的行（定时任务用，文档 10.4.5 的超时关单）。
 * <p>
 * 只取回补库存与名额必需的四个值：订单 id、场次、票种、用户。
 * 刻意不复用 {@link OrderRow}：关单是每分钟跑一次的高频任务，少 JOIN 三张表就少三分锁等待。
 */
@Data
public class ExpiredOrderRow {

    private Long id;
    private String orderNo;
    private Long userId;
    private Long eventId;
    private Long sessionId;
    /** 从 order_item 带出来的票种 id，回补库存用 */
    private Long ticketTypeId;
    private LocalDateTime expireTime;
}
