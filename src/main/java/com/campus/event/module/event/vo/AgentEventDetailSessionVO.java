package com.campus.event.module.event.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * getEventDetails 里的场次（文档 14.5.2 的 sessions 元素）。
 * 只返回 OPEN 场次：关闭的场次报名一定失败，塞给模型只会诱导它推荐不能报的场次。
 */
@Data
public class AgentEventDetailSessionVO {

    private Long sessionId;

    private String title;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer remaining;

    private List<AgentTicketBriefVO> ticketTypes;
}
