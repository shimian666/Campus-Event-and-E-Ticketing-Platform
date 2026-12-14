package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 电子票票面（GET /api/registrations/{id}/ticket，文档 9.4.4）。
 * <p>
 * 脱敏是刻意的：holderName 只显示姓氏（如「张*」），不返回学号与完整姓名；
 * 二维码内容里也只有 ticket_code。这样票面截图外传也拿不到个人信息，
 * 被他人抢先扫码时，核验记录里能查到扫码设备与时间，可追溯。
 */
@Data
@Schema(description = "电子票票面")
public class TicketVO {

    @Schema(description = "报名 id", example = "208")
    private Long registrationId;

    @Schema(description = "报名单号", example = "R20261213000208")
    private String registrationNo;

    @Schema(description = "票码（二维码内容），仅状态有效时返回", example = "EVT7K3M9Q2XB5N8P4")
    private String ticketCode;

    @Schema(description = "持票人，脱敏为「姓 + *」", example = "张*")
    private String holderName;

    @Schema(description = "活动标题", example = "人工智能前沿讲座")
    private String eventTitle;

    @Schema(description = "场次名称", example = "第一场 19:00")
    private String sessionTitle;

    @Schema(description = "场地名称", example = "学术报告厅")
    private String venueName;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private String startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 20:30:00")
    private String endTime;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "报名状态", example = "REGISTERED")
    private String status;

    @Schema(description = "参与须知", example = "请提前 15 分钟入场，需携带校园卡")
    private String notice;

    @Schema(description = "二维码图片地址；票已取消/退票时为 null", example = "/api/registrations/208/qrcode")
    private String qrcodeUrl;
}
