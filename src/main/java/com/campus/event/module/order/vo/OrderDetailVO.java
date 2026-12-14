package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单详情（文档 10.3 第 3 条：含明细快照与支付流水）。
 *
 * <p>registration 的三件套（id / 单号 / 票码）在未支付时为 null；
 * 票码只在这里给出，二维码图片仍走 /api/registrations/{registrationId}/qrcode。
 */
@Data
@Schema(description = "订单详情")
public class OrderDetailVO {

    @Schema(description = "订单 id", example = "1")
    private Long id;

    @Schema(description = "订单号", example = "OD20261220000001")
    private String orderNo;

    @Schema(description = "下单用户 id", example = "1")
    private Long userId;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "活动封面图片地址", example = "https://example.com/cover.jpg")
    private String coverUrl;

    @Schema(description = "活动组织者用户 id", example = "1")
    private Long organizerId;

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

    @Schema(description = "票种 id", example = "1")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    /** 1 可退 / 0 不可退，退款校验用 */
    @Schema(description = "是否可退：1 可退 / 0 不可退", example = "1")
    private Integer refundable;

    @Schema(description = "订单金额，单位元", example = "120.00")
    private BigDecimal amount;

    @Schema(description = "订单状态：PENDING / PAID / CANCELLED / REFUNDED / EXPIRED", example = "PAID")
    private OrderStatus status;

    @Schema(description = "支付渠道，未支付为空", example = "MOCK")
    private String payChannel;

    @Schema(description = "支付成功时间，未支付为空", example = "2026-12-20 19:00:00")
    private LocalDateTime payTime;

    @Schema(description = "支付截止时间", example = "2026-12-20 19:15:00")
    private LocalDateTime expireTime;

    @Schema(description = "订单创建时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;

    @Schema(description = "报名 id，未支付为空", example = "1")
    private Long registrationId;

    @Schema(description = "报名单号，未支付为空", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "票码，未支付为空", example = "TC20261220000001")
    private String ticketCode;

    @Schema(description = "报名状态，未支付为空", example = "REGISTERED")
    private RegistrationStatus registrationStatus;

    @Schema(description = "当前是否可支付", example = "true")
    private boolean canPay;

    @Schema(description = "当前是否可取消", example = "true")
    private boolean canCancel;

    @Schema(description = "当前是否可退款", example = "true")
    private boolean canRefund;

    /** 明细快照，一单一明细 */
    @Schema(description = "订单明细快照列表")
    private List<OrderItemVO> items;

    /** 支付流水，按时间正序；失败重试会有多条 */
    @Schema(description = "支付流水列表，按时间正序，失败重试会有多条")
    private List<PaymentVO> payments;
}
