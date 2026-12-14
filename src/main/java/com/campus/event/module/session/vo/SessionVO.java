package com.campus.event.module.session.vo;

import com.campus.event.module.session.entity.EventSession;
import com.campus.event.module.session.enums.SessionStatus;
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
public class SessionVO {

    private Long id;

    private Long eventId;

    /** 所属活动标题，详情页直接展示；列表里由 Service 从已加载的活动带过来 */
    private String eventTitle;

    private String title;

    private Long venueId;

    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer capacity;

    private Integer booked;

    /** capacity - booked，最小 0 */
    private Integer remaining;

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
