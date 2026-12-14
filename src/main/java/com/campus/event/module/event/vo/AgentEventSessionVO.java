package com.campus.event.module.event.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 智能体检索结果里的场次摘要（文档 14.5.1 的 sessions 元素）。
 * 只取开放场次；remaining 由 SQL 的 GREATEST(capacity - booked, 0) 算出。
 */
@Data
public class AgentEventSessionVO {

    /** 分组用，模型不需要看到 */
    private Long eventId;

    private Long sessionId;

    private String title;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer remaining;
}
