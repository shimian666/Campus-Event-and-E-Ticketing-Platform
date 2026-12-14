package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 我的订单列表项（GET /api/orders/my，文档 10.3）。
 * <p>
 * canPay / canCancel / canRefund 由服务端算好下发，前端不许自己按 status 推导——
 * 这是文档点名的返工点：「可退款」不只看订单状态，还要看报名是否已签到、票种是否可退、
 * 场次是否已开场。三处逻辑分散在前端和后端，改一处忘一处就会各说各话。
 */
@Data
@Schema(description = "订单列表项")
public class OrderSummaryVO {

    @Schema(description = "订单 id", example = "77")
    private Long id;

    @Schema(description = "订单号", example = "O20261213220077")
    private String orderNo;

    @Schema(description = "活动 id", example = "21")
    private Long eventId;

    @Schema(description = "活动标题", example = "人工智能前沿讲座")
    private String eventTitle;

    @Schema(description = "活动封面", example = "/files/cover/21.png")
    private String coverUrl;

    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场 19:00")
    private String sessionTitle;

    @Schema(description = "场地名称", example = "学术报告厅")
    private String venueName;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private String startTime;

    @Schema(description = "票种名称（成交快照）", example = "VIP 票")
    private String ticketTypeName;

    @Schema(description = "订单金额，两位小数字符串", example = "68.00")
    private String amount;

    @Schema(description = "订单状态", example = "PENDING")
    private String status;

    @Schema(description = "支付截止时间，仅 PENDING 有值", example = "2026-12-13 21:05:00")
    private String expireTime;

    @Schema(description = "支付时间，未支付为 null", example = "2026-12-13 20:52:31")
    private String payTime;

    @Schema(description = "下单时间", example = "2026-12-13 20:50:00")
    private String createdAt;

    @Schema(description = "关联报名 id，未支付为 null", example = "209")
    private Long registrationId;

    @Schema(description = "是否可发起支付", example = "true")
    private boolean canPay;

    @Schema(description = "是否可取消", example = "true")
    private boolean canCancel;

    @Schema(description = "是否可退款", example = "false")
    private boolean canRefund;
}
