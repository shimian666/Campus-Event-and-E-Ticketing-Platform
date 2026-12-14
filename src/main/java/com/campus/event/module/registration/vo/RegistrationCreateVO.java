package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 提交报名成功的响应（POST /api/registrations，文档 9.4.1 的 data）。
 * <p>
 * 字段与文档示例一一对应。注意<b>不返回 holderName 与二维码地址</b>：报名刚成功时前端会
 * 直接跳到票夹/票面页，票面里有脱敏姓名与 qrcodeUrl，重复下发只会让两处口径不一致。
 */
@Data
@Schema(description = "提交报名结果")
public class RegistrationCreateVO {

    @Schema(description = "报名 id", example = "208")
    private Long id;

    @Schema(description = "报名单号", example = "R20261213000208")
    private String registrationNo;

    @Schema(description = "电子票码（二维码内容）", example = "EVT7K3M9Q2XB5N8")
    private String ticketCode;

    @Schema(description = "活动 id", example = "21")
    private Long eventId;

    @Schema(description = "活动标题", example = "人工智能前沿讲座")
    private String eventTitle;

    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场 19:00")
    private String sessionTitle;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private String sessionStartTime;

    @Schema(description = "票种 id", example = "51")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "金额，字符串两位小数（免费票为 0.00）", example = "0.00")
    private String amount;

    @Schema(description = "报名状态", example = "REGISTERED")
    private String status;

    @Schema(description = "报名创建时间", example = "2026-12-13 20:40:12")
    private String createdAt;
}
