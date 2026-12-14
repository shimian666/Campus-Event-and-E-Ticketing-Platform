package com.campus.event.module.event.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 智能体检索结果里的一个活动（文档 14.5.1 的 events 元素）。
 *
 * <p>只给模型回答问题需要的字段：标题、分类、时间、场地、最低票价、剩余票数、场次。
 * 不带 description / notice / organizer，避免上下文被无关文本占满。
 */
@Data
public class AgentEventVO {

    private Long eventId;

    private String title;

    private String category;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String venueName;

    private BigDecimal minPrice;

    /** 在售票种剩余总量，口径与活动列表的 totalAvailable 一致 */
    private Integer remaining;

    private List<AgentEventSessionVO> sessions;
}
