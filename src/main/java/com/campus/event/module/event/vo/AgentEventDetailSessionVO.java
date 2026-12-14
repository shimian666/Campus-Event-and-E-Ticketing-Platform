package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * getEventDetails 里的场次（文档 14.5.2 的 sessions 元素）。
 * 只返回 OPEN 场次：关闭的场次报名一定失败，塞给模型只会诱导它推荐不能报的场次。
 */
@Data
@Schema(description = "智能体活动详情中的场次")
public class AgentEventDetailSessionVO {

    @Schema(description = "场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场")
    private String title;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "场次剩余名额", example = "100")
    private Integer remaining;

    @Schema(description = "该场次下的票种摘要列表", example = "[1,2]")
    private List<AgentTicketBriefVO> ticketTypes;
}
