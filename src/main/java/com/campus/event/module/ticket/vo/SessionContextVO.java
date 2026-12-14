package com.campus.event.module.ticket.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 票种维护用的场次上下文：一次查询拿到「这一场属于谁、容量多少、活动停没停」。
 *
 * <p>只读投影，字段来自 event_session 与 event_info。为什么放在票种模块自己的 XML 里：
 * 文档 2.6 规定 M5 只依赖 M4，而归属判定需要 event_info.organizer_id，
 * 走 M3/M4 的 Service 会让一次写操作多出两跳；这与 M3 读 ticket_type、
 * M4 读 event_info 的现成口径保持一致——跨模块只读投影放在自己的 Mapper，
 * 写操作永远只落自己的表。
 */
@Data
@Schema(description = "票种维护用的场次上下文")
public class SessionContextVO {

    @Schema(description = "场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场")
    private String sessionTitle;

    @Schema(description = "所属活动 ID", example = "1")
    private Long eventId;

    @Schema(description = "所属活动标题", example = "校园人工智能讲座")
    private String eventTitle;

    /** 活动创建者，用于「ORGANIZER 本人 / ADMIN」判定 */
    @Schema(description = "活动创建者用户 ID，用于判定组织者本人或管理员", example = "1")
    private Long organizerId;

    /** 场次名额上限，票种库存总和不得越过它（文档 8.4.1） */
    @Schema(description = "场次名额上限，票种库存总和不得越过它", example = "200")
    private Integer capacity;

    /** OPEN / CLOSED / FINISHED，原样透出，本模块只在展示与提示里用 */
    @Schema(description = "场次状态，取值 OPEN / CLOSED / FINISHED", example = "OPEN")
    private String sessionStatus;

    /** DRAFT / PUBLISHED / FINISHED / CANCELLED，决定票种能否被维护与对外可见 */
    @Schema(description = "活动状态，取值 DRAFT / PUBLISHED / FINISHED / CANCELLED", example = "PUBLISHED")
    private String eventStatus;
}
