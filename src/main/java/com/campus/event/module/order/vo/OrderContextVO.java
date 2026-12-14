package com.campus.event.module.order.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 下单事务的场次快照（文档 10.4.1 校验项）。
 *
 * <p>状态字段用 String 接收，由 Service 转成枚举再判定：
 * SQL 里本来就存的是 VARCHAR，直接映射枚举在脏数据下会抛转换异常，
 * 而这里更需要的是「一行断言式错误码」而不是异常堆栈。
 */
@Data
public class OrderContextVO {

    private Long sessionId;

    private String sessionTitle;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer capacity;

    private Integer booked;

    private String sessionStatus;

    private String venueName;

    private Long eventId;

    private String eventTitle;

    private String eventStatus;
}
