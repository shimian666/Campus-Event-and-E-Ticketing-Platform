package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 订单详情（GET /api/orders/{id}，文档 10.3）。
 * <p>
 * = 列表项的全部字段 + 明细 + 流水 + 票码。把它们放在一个接口里，是因为前端「订单详情」页
 * 一次要渲染三块内容（买什么、付了几次、票在哪），分三次请求会拼出不一致的中间态。
 */
@Data
@Schema(description = "订单详情")
public class OrderDetailVO {

    @Schema(description = "订单 id", example = "77")
    private Long id;

    @Schema(description = "订单号", example = "O20261213220077")
    private String orderNo;

    @Schema(description = "活动 id", example = "21")
    private Long eventId;

    @Schema(description = "活动标题", example = "人工智能前沿讲座")
    private String eventTitle;

    @Schema(description = "活动封面")
    private String coverUrl;

    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场 19:00")
    private String sessionTitle;

    @Schema(description = "场地名称", example = "学术报告厅")
    private String venueName;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private String startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private String endTime;

    @Schema(description = "订单金额", example = "68.00")
    private String amount;

    @Schema(description = "订单状态", example = "PAID")
    private String status;

    @Schema(description = "支付渠道", example = "MOCK")
    private String payChannel;

    @Schema(description = "支付时间", example = "2026-12-13 20:52:31")
    private String payTime;

    @Schema(description = "支付截止时间", example = "2026-12-13 21:05:00")
    private String expireTime;

    @Schema(description = "下单时间", example = "2026-12-13 20:50:00")
    private String createdAt;

    @Schema(description = "关联报名 id", example = "209")
    private Long registrationId;

    @Schema(description = "电子票码，未支付为 null", example = "EVT8M2N6R4TC9W1Z5")
    private String ticketCode;

    @Schema(description = "报名状态", example = "REGISTERED")
    private String registrationStatus;

    @Schema(description = "是否可支付")
    private boolean canPay;

    @Schema(description = "是否可取消")
    private boolean canCancel;

    @Schema(description = "是否可退款")
    private boolean canRefund;

    @Schema(description = "明细（一单一明细，仍用数组返回，便于前端统一渲染）")
    private List<OrderItemLineVO> items;

    @Schema(description = "支付流水，按时间正序，失败记录也在其中")
    private List<PaymentVO> payments;
}
