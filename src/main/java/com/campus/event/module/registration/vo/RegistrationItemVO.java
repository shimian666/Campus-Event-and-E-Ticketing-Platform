package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 票夹列表项（文档 9.4.3 的 records 元素）。
 * <p>
 * canCancel / canCheckIn **由服务端计算后下发**，前端不许自己按 status 推导规则——
 * 否则后端一改规则（比如取消窗口从 2 小时变 24 小时），前端就漏改。判定口径集中在
 * {@code RegistrationRule}。时间和金额按文档 3.7 返回字符串（金额两位小数）。
 */
@Data
@Schema(description = "票夹列表项")
public class RegistrationItemVO {

    @Schema(description = "报名 id", example = "208")
    private Long id;

    @Schema(description = "报名单号", example = "R20261213000208")
    private String registrationNo;

    @Schema(description = "活动 id", example = "21")
    private Long eventId;

    @Schema(description = "活动标题", example = "人工智能前沿讲座")
    private String eventTitle;

    @Schema(description = "活动封面", example = "/static/202612/ai.png")
    private String coverUrl;

    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场 19:00")
    private String sessionTitle;

    @Schema(description = "场地名称（event_session.venue_name 冗余列，免 JOIN venue）", example = "学术报告厅")
    private String venueName;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private String startTime;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "金额，字符串两位小数", example = "0.00")
    private String amount;

    @Schema(description = "报名状态", example = "REGISTERED")
    private String status;

    @Schema(description = "签到时间，未签到为 null", example = "null")
    private String checkInTime;

    @Schema(description = "是否可取消", example = "true")
    private Boolean canCancel;

    @Schema(description = "是否可签到（现在是否在入场时间窗内）", example = "false")
    private Boolean canCheckIn;
}
