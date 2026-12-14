package com.campus.event.module.venue.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 时段冲突里的单个场次（文档 5.4.4 响应里的 conflicts 元素）。
 *
 * <p>用可变 POJO 而不是 record：它由 MyBatis 的 resultType 直接映射，
 * 与 M10 的统计 VO 保持同一种写法，避免依赖构造器自动映射的编译参数。
 */
@Schema(description = "时段冲突里的单个场次")
@Data
public class VenueConflictVO {

    @Schema(description = "冲突场次的 ID", example = "1")
    private Long sessionId;

    /** 所属活动标题，前端提示里要带上，避免只显示「第一场」 */
    @Schema(description = "所属活动标题，提示文案里要带上")
    private String eventTitle;

    /** 场次名称，如「第一场 19:00」 */
    @Schema(description = "场次名称，如「第一场 19:00」", example = "第一场 19:00")
    private String title;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;
}
