package com.campus.event.module.session.vo;

import com.campus.event.module.session.entity.EventSession;
import com.campus.event.module.session.enums.SessionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 场次列表与详情共用的出参（文档 7.2 的「场次列表」「场次详情」）。
 *
 * <p>remaining 由本类算，不让前端各算一遍：capacity 与 booked 都是非空列，
 * 但取消活动回滚名额后 booked 可能小于历史值，用 Math.max 兜住负数展示。
 *
 * <p>eventTitle 在列表里其实可以由请求上下文得知，仍然返回：
 * 场次详情是独立路径 /api/sessions/{id}，前端不该为了显示活动名再发一次请求。
 */
@Data
@Schema(description = "场次列表与详情出参")
public class SessionVO {

    @Schema(description = "场次 ID", example = "1")
    private Long id;

    @Schema(description = "所属活动 ID", example = "1")
    private Long eventId;

    /** 所属活动标题，详情页直接展示；列表里由 Service 从已加载的活动带过来 */
    @Schema(description = "所属活动标题，详情页直接展示", example = "校园人工智能讲座")
    private String eventTitle;

    @Schema(description = "场次名称", example = "第一场")
    private String title;

    @Schema(description = "场地 ID，线上场次为 null", example = "1")
    private Long venueId;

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

    /** capacity - booked，最小 0 */
    @Schema(description = "剩余名额，等于 capacity 减 booked 且最小为 0", example = "150")
    private Integer remaining;

    @Schema(description = "场次状态，取值 OPEN / CLOSED / FINISHED", example = "OPEN")
    private SessionStatus status;

    public static SessionVO of(EventSession session, String eventTitle) {
        SessionVO vo = new SessionVO();
        vo.setId(session.getId());
        vo.setEventId(session.getEventId());
        vo.setEventTitle(eventTitle);
        vo.setTitle(session.getTitle());
        vo.setVenueId(session.getVenueId());
        vo.setVenueName(session.getVenueName());
        vo.setStartTime(session.getStartTime());
        vo.setEndTime(session.getEndTime());
        vo.setCapacity(session.getCapacity());
        vo.setBooked(session.getBooked());
        vo.setStatus(session.getStatus());

        int capacity = session.getCapacity() == null ? 0 : session.getCapacity();
        int booked = session.getBooked() == null ? 0 : session.getBooked();
        vo.setRemaining(Math.max(capacity - booked, 0));
        return vo;
    }
}
