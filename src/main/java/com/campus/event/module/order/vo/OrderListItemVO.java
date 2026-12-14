package com.campus.event.module.order.vo;

import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.registration.enums.RegistrationStatus;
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
public class OrderListItemVO {

    private Long id;

    private String orderNo;

    private Long eventId;

    private String eventTitle;

    private String coverUrl;

    private Long sessionId;

    private String sessionTitle;

    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String ticketTypeName;

    private BigDecimal amount;

    private OrderStatus status;

    private LocalDateTime payTime;

    private LocalDateTime expireTime;

    private LocalDateTime createdAt;

    /** 1 可退 / 0 不可退，canRefund 的判定输入之一 */
    private Integer refundable;

    /** 支付成功后才会有报名状态，未支付为 null */
    private RegistrationStatus registrationStatus;

    /** 待支付且未过 expire_time */
    private boolean canPay;

    /** 仅 PENDING 可取消 */
    private boolean canCancel;

    /** 已支付、报名未签到、票种可退、场次未开始 */
    private boolean canRefund;
}
