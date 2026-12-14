package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款判定所需的全部事实，一次查询取齐（文档 10.4.5 的校验表）。
 *
 * <p>不逐项去问 M6 的接口：退款的六个条件必须读同一时刻的快照，
 * 分成六次查询会出现「校验时还没签到、写库时已经签到」的竞态。
 */
@Data
@Schema(description = "退款判定所需的订单快照")
public class RefundContextVO {

    @Schema(description = "订单 id", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "OD20261220000001")
    private String orderNo;

    @Schema(description = "下单用户 id", example = "1")
    private Long userId;

    @Schema(description = "订单成交金额，单位元", example = "120.00")
    private BigDecimal amount;

    @Schema(description = "订单状态：PENDING / PAID / CANCELLED / REFUNDED / EXPIRED", example = "PAID")
    private OrderStatus status;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "场次 id", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "场次开始时间，用于判定是否已开场", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "票 id", example = "1")
    private Long ticketId;

    /** 1 可退 / 0 不可退 */
    @Schema(description = "是否可退：1 可退 / 0 不可退", example = "1")
    private Integer refundable;

    @Schema(description = "报名 id", example = "1")
    private Long registrationId;

    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "REGISTERED")
    private RegistrationStatus registrationStatus;
}
