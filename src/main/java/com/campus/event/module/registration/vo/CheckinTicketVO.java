package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * M8 扫码核验所需的报名快照（文档 11.4.2 判定顺序的输入）。
 *
 * <p>一次查询取齐判定要用的全部事实：有没有这张票、票是否已取消、属于哪个场次、
 * 场次时间窗、持票人、票种名称、活动归属。M8 不再二次查库，
 * 判定顺序里每一步都是对这份快照的判断。
 *
 * <p>为什么由 M6 提供而不是 M8 自己写 SQL：registration 与 ticket_type 的读写属于 M6、M5，
 * 文档 2.6 规定 M8 依赖 M6，跨模块读别人的表会让表归属失效。
 */
@Data
public class CheckinTicketVO {

    private Long registrationId;

    private String registrationNo;

    private String ticketCode;

    private Long userId;

    /** 持票人真实姓名，出参前由 M8 脱敏成「张*」 */
    private String holderName;

    private Long eventId;

    private String eventTitle;

    /** 活动组织者，M8 判「ORGANIZER 本人」用 */
    private Long organizerId;

    private Long sessionId;

    private String sessionTitle;

    private LocalDateTime sessionStart;

    private LocalDateTime sessionEnd;

    private String ticketTypeName;

    private RegistrationStatus status;

    /** 非空表示已核验过，重复扫码时回带首次入场时间 */
    private LocalDateTime checkInTime;
}
