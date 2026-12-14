package com.campus.event.module.session.vo;

import com.campus.event.module.session.enums.SessionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 场次实时余量（文档 7.2、7.3 第 32 条 GET /api/sessions/{id}/availability）。
 *
 * <p>两层容量一起返回：capacity—booked 是场次总量，票种的 availableStock 是票量。
 * 报名时两层同时扣减，任何一层不足都会整体回滚（文档 7.1），
 * 因此这里两个数都要给，前端不能只看其中一层。
 *
 * <p>该接口要求登录（文档 7.3）；CLOSED 场次仍然能查余量，
 * 只是新的报名会被 30007 拒掉。时间格式走 JacksonConfig 的全局约定，不在字段上重复标注。
 */
@Data
@Schema(description = "场次实时余量")
public class SessionAvailabilityVO {

    @Schema(description = "场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "所属活动 ID", example = "1")
    private Long eventId;

    @Schema(description = "所属活动标题", example = "校园人工智能讲座")
    private String eventTitle;

    @Schema(description = "场次名称", example = "第一场")
    private String title;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "场次状态，取值 OPEN / CLOSED / FINISHED", example = "OPEN")
    private SessionStatus status;

    @Schema(description = "场次名额上限", example = "200")
    private Integer capacity;

    @Schema(description = "场次已报名人数", example = "50")
    private Integer booked;

    @Schema(description = "场次剩余名额，等于 capacity 减 booked 且最小为 0", example = "150")
    private Integer remaining;

    /** 该场次下全部未删除的票种，含已下架（status=OFFLINE）的行，便于组织者排查 */
    @Schema(description = "该场次下全部未删除的票种余量，包含已下架票种", example = "[1,2]")
    private List<TicketStockVO> ticketTypes;
}
