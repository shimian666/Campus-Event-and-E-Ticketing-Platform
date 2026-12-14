package com.campus.event.module.order.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单「行对象」：订单 + 明细 + 场次 + 活动 + 报名状态的扁平投影。
 * <p>
 * 内部使用、不出 Service（Controller 只看 VO）。之所以做成一行平铺而不是嵌套对象，
 * 是为了让「我的订单」「订单详情」「退款判定」「待关单扫描」共用同一条 SELECT，
 * 避免同一个订单在不同接口里出现不同的字段组合（那是最常见的口径漂移）。
 * <p>
 * 跨模块表（event_info / event_session / ticket_type / order_item / registration）
 * 在这里**只读**；写操作仍然只发生在 ticket_order / order_item / payment_record 三张本模块表上。
 */
@Data
public class OrderRow {

    // ---------- ticket_order ----------
    private Long id;
    private String orderNo;
    private Long userId;
    private Long eventId;
    private Long sessionId;
    private Long registrationId;
    private BigDecimal amount;
    /** PENDING / PAID / CANCELLED / REFUNDED / EXPIRED */
    private String status;
    private String payChannel;
    private LocalDateTime payTime;
    private LocalDateTime expireTime;
    private LocalDateTime createdAt;

    // ---------- event_info ----------
    private String eventTitle;
    private String coverUrl;
    private Long organizerId;

    // ---------- event_session ----------
    private String sessionTitle;
    private String venueName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    // ---------- order_item + ticket_type ----------
    private Long ticketTypeId;
    private String ticketTypeName;
    private BigDecimal unitPrice;
    /** 1 可退 / 0 不可退：退款判定要看票种，不看订单 */
    private Integer refundable;

    // ---------- registration（支付后才存在） ----------
    private String registrationStatus;
    private String ticketCode;
}
