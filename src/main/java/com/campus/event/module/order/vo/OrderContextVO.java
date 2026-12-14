package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "下单事务使用的场次快照")
public class OrderContextVO {

    @Schema(description = "场次 id", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "场次总名额", example = "200")
    private Integer capacity;

    @Schema(description = "已占用名额数", example = "56")
    private Integer booked;

    @Schema(description = "场次状态：OPEN 开放报名 / CLOSED 已截止 / FINISHED 已结束", example = "OPEN")
    private String sessionStatus;

    @Schema(description = "场地名称，线上活动为空", example = "大学生活动中心")
    private String venueName;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "活动状态：DRAFT 草稿 / PUBLISHED 已发布 / FINISHED 已结束 / CANCELLED 已取消", example = "PUBLISHED")
    private String eventStatus;
}
