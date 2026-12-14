package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 下单结果（POST /api/orders，文档 10.4.1）。
 * <p>
 * 回 serverTime 是为了让前端算 15 分钟倒计时时不依赖本机时钟：客户端时间被人为改过时，
 * 用 expireTime - serverTime 得到的剩余秒数才是准的。
 */
@Data
@Schema(description = "下单结果")
public class OrderCreateVO {

    @Schema(description = "订单 id", example = "77")
    private Long id;

    @Schema(description = "订单号", example = "O20261213220077")
    private String orderNo;

    @Schema(description = "活动 id", example = "21")
    private Long eventId;

    @Schema(description = "活动标题", example = "人工智能前沿讲座")
    private String eventTitle;

    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场 19:00")
    private String sessionTitle;

    @Schema(description = "票种 id", example = "52")
    private Long ticketTypeId;

    @Schema(description = "票种名称（成交快照）", example = "VIP 票")
    private String ticketTypeName;

    @Schema(description = "订单金额，两位小数字符串", example = "68.00")
    private String amount;

    @Schema(description = "订单状态", example = "PENDING")
    private String status;

    @Schema(description = "支付截止时间", example = "2026-12-13 21:05:00")
    private String expireTime;

    @Schema(description = "服务端当前时间，供前端算倒计时", example = "2026-12-13 20:50:00")
    private String serverTime;
}
