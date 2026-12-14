package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 活动报名名单的一项（GET /api/events/{eventId}/registrations，文档 9.4.7）。
 * <p>
 * 与票夹项的区别是「谁在看」：票夹是本人看自己（姓名脱敏成「熊*」），名单是组织者
 * 现场对证件（需要全名），因此这里 realName 是全名、studentNo 做了中段脱敏
 * （2024****39，能核对到人不泄露完整学号）。
 */
@Data
@Schema(description = "活动报名名单项")
public class EventRegistrationItemVO {

    @Schema(description = "报名 id", example = "208")
    private Long id;

    @Schema(description = "报名单号", example = "R20261213000208")
    private String registrationNo;

    @Schema(description = "电子票码", example = "EVT7K3M9Q2XB5N8")
    private String ticketCode;

    @Schema(description = "持票人真实姓名（组织者现场对名单用）", example = "熊步云")
    private String realName;

    @Schema(description = "学号，中段脱敏", example = "2024****39")
    private String studentNo;

    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场 19:00")
    private String sessionTitle;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private String startTime;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "报名状态", example = "REGISTERED")
    private String status;

    @Schema(description = "签到时间，未签到为 null", example = "null")
    private String checkInTime;

    @Schema(description = "报名创建时间", example = "2026-12-13 20:40:12")
    private String createdAt;
}
