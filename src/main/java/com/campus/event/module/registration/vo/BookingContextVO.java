package com.campus.event.module.registration.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报名事务用的场次上下文：一条 SQL 取齐场次、活动与归属信息。
 *
 * <p>为什么一次性取而不是分别调 M4 / M3 的 Service：报名是事务内的一致性判断
 * （场次状态、开始时间、名额、活动状态、活动归属要在同一快照上成立），
 * 分三次调用会读到三个不同时刻的值。跨模块只读本 VO，不把 EventSession / EventInfo 实体带出来。
 */
@Data
public class BookingContextVO {

    private Long sessionId;

    private String sessionTitle;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 场次总名额 */
    private Integer capacity;

    /** 已报名人数 */
    private Integer booked;

    /** OPEN / CLOSED / FINISHED */
    private String sessionStatus;

    /** 场地名称冗余副本，线上活动为空 */
    private String venueName;

    private Long eventId;

    private String eventTitle;

    /** DRAFT / PUBLISHED / FINISHED / CANCELLED */
    private String eventStatus;

    private Long organizerId;

    /** 活动须知，电子票票面直接展示 */
    private String eventNotice;
}
