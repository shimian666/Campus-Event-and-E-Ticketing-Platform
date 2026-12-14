package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "扫码核验所需的报名快照")
public class CheckinTicketVO {

    @Schema(description = "报名 id", example = "1")
    private Long registrationId;

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "票码", example = "TC20261220000001")
    private String ticketCode;

    @Schema(description = "持票人用户 id", example = "1")
    private Long userId;

    /** 持票人真实姓名，出参前由 M8 脱敏成「张*」 */
    @Schema(description = "持票人真实姓名，出参前脱敏成「张*」", example = "张*")
    private String holderName;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    /** 活动组织者，M8 判「ORGANIZER 本人」用 */
    @Schema(description = "活动组织者用户 id，用于判定 ORGANIZER 本人核验", example = "1")
    private Long organizerId;

    @Schema(description = "场次 id", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime sessionStart;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime sessionEnd;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "REGISTERED")
    private RegistrationStatus status;

    /** 非空表示已核验过，重复扫码时回带首次入场时间 */
    @Schema(description = "首次入场核验时间，为空表示尚未核验", example = "2026-12-20 19:00:00")
    private LocalDateTime checkInTime;
}
