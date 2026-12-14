package com.campus.event.module.venue.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 时段冲突里的单个场次（文档 5.4.4 响应里的 conflicts 元素）。
 *
 * <p>用可变 POJO 而不是 record：它由 MyBatis 的 resultType 直接映射，
 * 与 M10 的统计 VO 保持同一种写法，避免依赖构造器自动映射的编译参数。
 */
@Data
public class VenueConflictVO {

    private Long sessionId;

    /** 所属活动标题，前端提示里要带上，避免只显示「第一场」 */
    private String eventTitle;

    /** 场次名称，如「第一场 19:00」 */
    private String title;

    private LocalDateTime startTime;

    private LocalDateTime endTime;
}
