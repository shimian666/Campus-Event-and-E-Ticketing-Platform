package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 下单成功的返回体（文档 10.4.1 的成功示例）。
 *
 * <p>serverTime 与 expireTime 一起下发，前端倒计时用两者之差，
 * 不依赖客户端时钟——客户端时间不准时倒计时会提前或延后关单。
 */
@Data
@Schema(description = "下单成功返回体")
public class OrderCreatedVO {

    @Schema(description = "订单 id", example = "1")
    private Long id;

    @Schema(description = "订单号", example = "OD20261220000001")
    private String orderNo;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "场次 id", example = "1")
    private Long sessionId;

    @Schema(description = "票种 id", example = "1")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "订单金额，单位元", example = "120.00")
    private BigDecimal amount;

    @Schema(description = "订单状态：PENDING / PAID / CANCELLED / REFUNDED / EXPIRED", example = "PENDING")
    private OrderStatus status;

    @Schema(description = "支付截止时间，与 serverTime 之差即剩余支付时间", example = "2026-12-20 19:15:00")
    private LocalDateTime expireTime;

    @Schema(description = "服务端当前时间，供前端校时", example = "2026-12-20 19:00:00")
    private LocalDateTime serverTime;
}
