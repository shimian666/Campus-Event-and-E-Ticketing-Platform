package com.campus.event.module.registration.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报名「行对象」——只读查询的扁平结果，模块内部使用。
 * <p>
 * 为什么不直接映射成 Entity：票面与列表需要的 eventTitle / sessionTitle / venueName /
 * ticketTypeName 都在别的表上，Entity 里不该出现非本表字段（否则 INSERT 会带着它们）。
 * 这个类也**不出 Service**：Controller 只看到 VO。
 * <p>
 * 跨模块 JOIN 的说明：event_info / event_session / ticket_type / sys_user 都是**只读投影**，
 * 报告类查询不做回写，因此按文档「只读可联查、写只走对方 Service」处理。
 * 若 M1 后续提供 UserService.getRealName()，可把 sys_user 这一段改成服务调用。
 */
@Data
public class RegistrationRow {

    // ---------- registration ----------
    private Long id;
    private String registrationNo;
    private String ticketCode;
    private Long userId;
    private Long eventId;
    private Long sessionId;
    private Long ticketId;
    private BigDecimal amount;
    private String status;
    private LocalDateTime checkInTime;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;

    // ---------- event_info ----------
    private String eventTitle;
    private String coverUrl;
    /** 参与须知（票面底部那句提示） */
    private String eventNotice;
    /** 组织者 id，用于 ORGANIZER 角色的归属校验 */
    private Long organizerId;

    // ---------- event_session ----------
    private String sessionTitle;
    private String venueName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    // ---------- ticket_type ----------
    private String ticketTypeName;
    /** FREE / PAID / REALNAME */
    private String ticketType;
    /** 1 可退 / 0 不可退，参与 canCancel 判定 */
    private Integer refundable;

    // ---------- sys_user（仅详情/票面取，用于脱敏展示） ----------
    private String realName;
    private String studentNo;
}
