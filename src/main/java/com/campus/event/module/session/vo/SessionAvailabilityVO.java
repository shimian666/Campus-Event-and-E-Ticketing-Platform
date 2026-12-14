package com.campus.event.module.session.vo;

import com.campus.event.module.session.enums.SessionStatus;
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
public class SessionAvailabilityVO {

    private Long sessionId;

    private Long eventId;

    private String eventTitle;

    private String title;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private SessionStatus status;

    private Integer capacity;

    private Integer booked;

    private Integer remaining;

    /** 该场次下全部未删除的票种，含已下架（status=OFFLINE）的行，便于组织者排查 */
    private List<TicketStockVO> ticketTypes;
}
