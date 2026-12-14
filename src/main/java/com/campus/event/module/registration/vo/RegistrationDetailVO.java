package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 报名详情（GET /api/registrations/{id}）。
 * <p>
 * 说明：文档 9.3 第 3 号接口只给了「报名详情」一句话，9.4 没有单独定义响应体。
 * 这里按「票夹项 + 场次结束时间 + 参与须知 + 可执行动作」设计，字段是票夹项的超集，
 * 前端可以用同一个组件渲染票夹与详情。多出的字段已在本注释中标注来源，答辩时以此为准。
 */
@Data
@Schema(description = "报名详情")
public class RegistrationDetailVO {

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

    @Schema(description = "场地名称", example = "学术报告厅")
    private String venueName;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private String startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 20:30:00")
    private String endTime;

    @Schema(description = "票种 id", example = "51")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "票种类型：FREE / PAID / REALNAME", example = "FREE")
    private String ticketType;

    @Schema(description = "金额，字符串两位小数", example = "0.00")
    private String amount;

    @Schema(description = "报名状态", example = "REGISTERED")
    private String status;

    @Schema(description = "签到时间，未签到为 null", example = "null")
    private String checkInTime;

    @Schema(description = "取消时间，未取消为 null", example = "null")
    private String cancelledAt;

    @Schema(description = "报名创建时间", example = "2026-12-13 20:40:12")
    private String createdAt;

    @Schema(description = "参与须知（event_info.notice）", example = "请提前 15 分钟入场，需携带校园卡")
    private String notice;

    @Schema(description = "二维码图片地址；状态为 CANCELLED/REFUNDED 时为 null（票码已作废）",
            example = "/api/registrations/208/qrcode")
    private String qrcodeUrl;

    @Schema(description = "是否可取消", example = "true")
    private Boolean canCancel;

    @Schema(description = "是否可签到", example = "false")
    private Boolean canCheckIn;
}
