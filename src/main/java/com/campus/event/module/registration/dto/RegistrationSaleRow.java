package com.campus.event.module.registration.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 提交报名的「取数行」：一次 JOIN 把校验所需的场次、活动、票种三张表字段全带出来。
 * <p>
 * 为什么不是三次单表查询：文档 9.5 的校验清单要同时看 session.status / start_time /
 * event.status / ticket.session_id / ticket.type / 售卖窗口。分三次查，三次之间就多出两个
 * 并发窗口（查完场次后场次被关闭），而这里只需要「取数那一刻是否可报」的单一快照。
 * 真正的并发防线仍然是后面的两条原子 UPDATE，不是这次查询。
 * <p>
 * 这个类不出 Service（Controller 只看 VO），与 {@link RegistrationRow} 同一定位。
 */
@Data
public class RegistrationSaleRow {

    // ---------- event_session ----------
    private Long sessionId;
    private String sessionTitle;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** OPEN / CLOSED / FINISHED */
    private String sessionStatus;
    private Integer capacity;
    private Integer booked;

    // ---------- event_info ----------
    private Long eventId;
    private String eventTitle;
    /** DRAFT / PUBLISHED / FINISHED / CANCELLED */
    private String eventStatus;
    private Long organizerId;

    // ---------- ticket_type ----------
    private Long ticketId;
    /** ticket_type.session_id，用于校验票种是否属于请求的场次（40005） */
    private Long ticketSessionId;
    private String ticketTypeName;
    /** FREE / PAID / REALNAME */
    private String ticketType;
    private BigDecimal price;
    /** ON_SALE / SOLD_OUT / OFFLINE */
    private String ticketStatus;
    private LocalDateTime saleStart;
    private LocalDateTime saleEnd;
    private Integer availableStock;
    private Integer refundable;
}
