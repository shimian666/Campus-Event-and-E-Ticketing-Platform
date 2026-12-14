package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 我的订单列表项（文档 10.3 第 2 条）。
 *
 * <p>canPay / canCancel / canRefund 由服务端算好下发，前端只按布尔值渲染按钮。
 * 让前端自己按状态推导规则，后端一改规则前端就漏改（与 M6 的 canCancel 同一口径）。
 */
@Data
@Schema(description = "我的订单列表项")
public class OrderListItemVO {

    @Schema(description = "订单 id", example = "1")
    private Long id;

    @Schema(description = "订单号", example = "OD20261220000001")
    private String orderNo;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "活动封面图片地址", example = "https://example.com/cover.jpg")
    private String coverUrl;

    @Schema(description = "场次 id", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "场地名称，线上活动为空", example = "大学生活动中心")
    private String venueName;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "订单金额，单位元", example = "120.00")
    private BigDecimal amount;

    @Schema(description = "订单状态：PENDING / PAID / CANCELLED / REFUNDED / EXPIRED", example = "PAID")
    private OrderStatus status;

    @Schema(description = "支付成功时间，未支付为空", example = "2026-12-20 19:00:00")
    private LocalDateTime payTime;

    @Schema(description = "支付截止时间", example = "2026-12-20 19:15:00")
    private LocalDateTime expireTime;

    @Schema(description = "订单创建时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;

    /** 1 可退 / 0 不可退，canRefund 的判定输入之一 */
    @Schema(description = "是否可退：1 可退 / 0 不可退", example = "1")
    private Integer refundable;

    /** 支付成功后才会有报名状态，未支付为 null */
    @Schema(description = "报名状态，支付成功后才会有值", example = "REGISTERED")
    private RegistrationStatus registrationStatus;

    /** 待支付且未过 expire_time */
    @Schema(description = "当前是否可支付", example = "true")
    private boolean canPay;

    /** 仅 PENDING 可取消 */
    @Schema(description = "当前是否可取消", example = "true")
    private boolean canCancel;

    /** 已支付、报名未签到、票种可退、场次未开始 */
    @Schema(description = "当前是否可退款", example = "false")
    private boolean canRefund;
}
