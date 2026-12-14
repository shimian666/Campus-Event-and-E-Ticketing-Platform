package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "智能体检索结果中的活动摘要")
public class AgentEventVO {

    @Schema(description = "活动 ID", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园人工智能讲座")
    private String title;

    @Schema(description = "活动分类，取值 LECTURE / CONTEST / SHOW / CLUB", example = "LECTURE")
    private String category;

    @Schema(description = "活动开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "活动结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "场地名称", example = "图书馆报告厅")
    private String venueName;

    @Schema(description = "在售票种的最低票价", example = "120.00")
    private BigDecimal minPrice;

    /** 在售票种剩余总量，口径与活动列表的 totalAvailable 一致 */
    @Schema(description = "在售票种剩余总量，口径与活动列表的 totalAvailable 一致", example = "100")
    private Integer remaining;

    @Schema(description = "该活动下仍开放的场次列表", example = "[1,2]")
    private List<AgentEventSessionVO> sessions;
}
