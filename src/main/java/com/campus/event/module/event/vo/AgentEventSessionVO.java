package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 智能体检索结果里的场次摘要（文档 14.5.1 的 sessions 元素）。
 * 只取开放场次；remaining 由 SQL 的 GREATEST(capacity - booked, 0) 算出。
 */
@Data
@Schema(description = "智能体检索结果中的场次摘要")
public class AgentEventSessionVO {

    /** 分组用，模型不需要看到 */
    @Schema(description = "所属活动 ID，仅用于分组", example = "1")
    private Long eventId;

    @Schema(description = "场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场")
    private String title;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "场次剩余名额，最小为 0", example = "100")
    private Integer remaining;
}
