package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "报名事务使用的场次上下文快照")
public class BookingContextVO {

    @Schema(description = "场次 id", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    /** 场次总名额 */
    @Schema(description = "场次总名额", example = "200")
    private Integer capacity;

    /** 已报名人数 */
    @Schema(description = "已报名人数", example = "56")
    private Integer booked;

    /** OPEN / CLOSED / FINISHED */
    @Schema(description = "场次状态：OPEN 开放报名 / CLOSED 已截止 / FINISHED 已结束", example = "OPEN")
    private String sessionStatus;

    /** 场地名称冗余副本，线上活动为空 */
    @Schema(description = "场地名称冗余副本，线上活动为空", example = "大学生活动中心")
    private String venueName;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    /** DRAFT / PUBLISHED / FINISHED / CANCELLED */
    @Schema(description = "活动状态：DRAFT 草稿 / PUBLISHED 已发布 / FINISHED 已结束 / CANCELLED 已取消", example = "PUBLISHED")
    private String eventStatus;

    @Schema(description = "活动组织者用户 id", example = "1")
    private Long organizerId;

    /** 活动须知，电子票票面直接展示 */
    @Schema(description = "活动须知，电子票票面直接展示", example = "请提前 30 分钟入场")
    private String eventNotice;
}
