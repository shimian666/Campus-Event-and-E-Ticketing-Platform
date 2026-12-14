package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.registration.enums.RegistrationStatus;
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
public class OrderDetailVO {

    private Long id;

    private String orderNo;

    private Long userId;

    private Long eventId;

    private String eventTitle;

    private String coverUrl;

    private Long organizerId;

    private Long sessionId;

    private String sessionTitle;

    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Long ticketTypeId;

    private String ticketTypeName;

    /** 1 可退 / 0 不可退，退款校验用 */
    private Integer refundable;

    private BigDecimal amount;

    private OrderStatus status;

    private String payChannel;

    private LocalDateTime payTime;

    private LocalDateTime expireTime;

    private LocalDateTime createdAt;

    private Long registrationId;

    private String registrationNo;

    private String ticketCode;

    private RegistrationStatus registrationStatus;

    private boolean canPay;

    private boolean canCancel;

    private boolean canRefund;

    /** 明细快照，一单一明细 */
    private List<OrderItemVO> items;

    /** 支付流水，按时间正序；失败重试会有多条 */
    private List<PaymentVO> payments;
}
