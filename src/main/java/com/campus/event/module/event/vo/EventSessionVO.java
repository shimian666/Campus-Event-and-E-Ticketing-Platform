package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动详情里的场次（文档 6.4.2 的 sessions 元素）。
 *
 * <p>status 用 String 而不是 M4 的枚举：场次状态枚举属于场次模块，
 * 活动模块只需要原样透出 OPEN / CLOSED / FINISHED，不 import 上层模块的类型。
 */
@Data
@Schema(description = "活动详情中的场次")
public class EventSessionVO {

    @Schema(description = "场次 ID", example = "1")
    private Long id;

    @Schema(description = "场次名称", example = "第一场")
    private String title;

    @Schema(description = "场地名称", example = "图书馆报告厅")
    private String venueName;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "场次名额上限", example = "200")
    private Integer capacity;

    @Schema(description = "已报名人数", example = "50")
    private Integer booked;

    /** capacity - booked，由 Service 计算，避免前端各算一遍出现负数展示 */
    @Schema(description = "剩余名额，等于 capacity 减 booked 且最小为 0", example = "150")
    private Integer remaining;

    @Schema(description = "场次状态，取值 OPEN / CLOSED / FINISHED", example = "OPEN")
    private String status;

    @Schema(description = "该场次下的票种余量列表", example = "[1,2]")
    private List<EventTicketTypeVO> ticketTypes;
}
