package com.campus.event.module.order.convert;

import com.campus.event.module.order.dto.OrderItemRow;
import com.campus.event.module.order.dto.OrderRow;
import com.campus.event.module.order.dto.PaymentRow;
import com.campus.event.module.order.dto.TicketSaleRow;
import com.campus.event.module.order.entity.TicketOrder;
import com.campus.event.module.order.support.OrderRule;
import com.campus.event.module.order.vo.OrderConflictVO;
import com.campus.event.module.order.vo.OrderCreateVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderItemLineVO;
import com.campus.event.module.order.vo.OrderSummaryVO;
import com.campus.event.module.order.vo.PayResultVO;
import com.campus.event.module.order.vo.PaymentVO;
import com.campus.event.module.order.vo.RegistrationBriefVO;
import com.campus.event.module.registration.dto.RegistrationTicket;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 订单实体/行 → VO（Entity 不出 Service，Controller 只看得到 VO）。
 * <p>
 * 三类格式化统一在这里做，Service 只负责业务：
 * <ul>
 *   <li>时间 → {@code yyyy-MM-dd HH:mm:ss}（文档 3.7）；</li>
 *   <li>金额 → 两位小数字符串，<b>不用 double</b>：JSON 里 68.00 用 double 会变 68，
 *       合计一栏还会出现 0.30000000000000004；</li>
 *   <li>布尔能力位（canPay/canCancel/canRefund）→ 由 {@link OrderRule} 算好下发，
 *       前端不许自己按 status 推导。</li>
 * </ul>
 */
public final class OrderConverter {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private OrderConverter() {
    }

    /** 下单响应：来源是「刚插入的订单实体 + 下单前取到的票种快照」 */
    public static OrderCreateVO toCreate(TicketOrder order, TicketSaleRow sale, LocalDateTime now) {
        OrderCreateVO vo = new OrderCreateVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setEventId(order.getEventId());
        vo.setEventTitle(sale.getEventTitle());
        vo.setSessionId(order.getSessionId());
        vo.setSessionTitle(sale.getSessionTitle());
        vo.setTicketTypeId(sale.getTicketTypeId());
        vo.setTicketTypeName(sale.getTicketName());
        vo.setAmount(money(order.getAmount()));
        vo.setStatus(order.getStatus());
        vo.setExpireTime(format(order.getExpireTime()));
        // serverTime 供前端算倒计时，避免「用户手机时间不准 → 倒计时直接是负数」
        vo.setServerTime(format(now));
        return vo;
    }

    public static OrderSummaryVO toSummary(OrderRow row, OrderRule rule, LocalDateTime now) {
        OrderSummaryVO vo = new OrderSummaryVO();
        vo.setId(row.getId());
        vo.setOrderNo(row.getOrderNo());
        vo.setEventId(row.getEventId());
        vo.setEventTitle(row.getEventTitle());
        vo.setCoverUrl(row.getCoverUrl());
        vo.setSessionId(row.getSessionId());
        vo.setSessionTitle(row.getSessionTitle());
        vo.setVenueName(row.getVenueName());
        vo.setStartTime(format(row.getStartTime()));
        vo.setTicketTypeName(row.getTicketTypeName());
        vo.setAmount(money(row.getAmount()));
        vo.setStatus(row.getStatus());
        // 非 PENDING 的订单不该显示倒计时：给 null 而不是空串，前端判空更直观
        vo.setExpireTime(format(row.getExpireTime()));
        vo.setPayTime(format(row.getPayTime()));
        vo.setCreatedAt(format(row.getCreatedAt()));
        vo.setRegistrationId(row.getRegistrationId());
        vo.setCanPay(rule.canPay(row, now));
        vo.setCanCancel(rule.canCancel(row));
        vo.setCanRefund(rule.canRefund(row, now));
        return vo;
    }

    public static OrderDetailVO toDetail(OrderRow row, OrderRule rule,
                                         List<OrderItemRow> items, List<PaymentRow> payments,
                                         LocalDateTime now) {
        OrderDetailVO vo = new OrderDetailVO();
        vo.setId(row.getId());
        vo.setOrderNo(row.getOrderNo());
        vo.setEventId(row.getEventId());
        vo.setEventTitle(row.getEventTitle());
        vo.setCoverUrl(row.getCoverUrl());
        vo.setSessionId(row.getSessionId());
        vo.setSessionTitle(row.getSessionTitle());
        vo.setVenueName(row.getVenueName());
        vo.setStartTime(format(row.getStartTime()));
        vo.setEndTime(format(row.getEndTime()));
        vo.setAmount(money(row.getAmount()));
        vo.setStatus(row.getStatus());
        vo.setPayChannel(row.getPayChannel());
        vo.setPayTime(format(row.getPayTime()));
        vo.setExpireTime(format(row.getExpireTime()));
        vo.setCreatedAt(format(row.getCreatedAt()));
        vo.setRegistrationId(row.getRegistrationId());
        vo.setTicketCode(row.getTicketCode());
        vo.setRegistrationStatus(row.getRegistrationStatus());
        vo.setCanPay(rule.canPay(row, now));
        vo.setCanCancel(rule.canCancel(row));
        vo.setCanRefund(rule.canRefund(row, now));
        vo.setItems(toItemLines(items));
        vo.setPayments(toPayments(payments));
        return vo;
    }

    public static List<OrderItemLineVO> toItemLines(List<OrderItemRow> rows) {
        return rows.stream().map(OrderConverter::toItemLine).collect(Collectors.toList());
    }

    public static OrderItemLineVO toItemLine(OrderItemRow row) {
        OrderItemLineVO vo = new OrderItemLineVO();
        vo.setTicketTypeId(row.getTicketId());
        vo.setTicketName(row.getTicketName());
        vo.setUnitPrice(money(row.getUnitPrice()));
        vo.setQuantity(row.getQuantity());
        vo.setSubtotal(money(row.getSubtotal()));
        return vo;
    }

    public static List<PaymentVO> toPayments(List<PaymentRow> rows) {
        return rows.stream().map(OrderConverter::toPayment).collect(Collectors.toList());
    }

    public static PaymentVO toPayment(PaymentRow row) {
        PaymentVO vo = new PaymentVO();
        vo.setId(row.getId());
        vo.setPaymentNo(row.getPaymentNo());
        vo.setChannel(row.getChannel());
        vo.setAmount(money(row.getAmount()));
        vo.setStatus(row.getStatus());
        vo.setPaidAt(format(row.getPaidAt()));
        vo.setCreatedAt(format(row.getCreatedAt()));
        vo.setFailReason(row.getFailReason());
        return vo;
    }

    public static RegistrationBriefVO toRegistrationBrief(RegistrationTicket ticket) {
        RegistrationBriefVO vo = new RegistrationBriefVO();
        vo.setId(ticket.id());
        vo.setRegistrationNo(ticket.registrationNo());
        vo.setTicketCode(ticket.ticketCode());
        vo.setStatus(ticket.status());
        return vo;
    }

    /** 支付结果：订单侧的四个字段 + 流水号 + 新签发的电子票 */
    public static PayResultVO toPayResult(OrderRow row, String paymentNo, RegistrationTicket ticket) {
        PayResultVO vo = new PayResultVO();
        vo.setOrderId(row.getId());
        vo.setOrderNo(row.getOrderNo());
        vo.setStatus(row.getStatus());
        vo.setPayTime(format(row.getPayTime()));
        vo.setPaymentNo(paymentNo);
        vo.setRegistration(toRegistrationBrief(ticket));
        return vo;
    }

    /** 重复下单（60002）时随错误下发的纠偏数据 */
    public static OrderConflictVO toConflict(OrderRow activeOrder) {
        OrderConflictVO vo = new OrderConflictVO();
        vo.setOrderId(activeOrder.getId());
        vo.setExpireTime(format(activeOrder.getExpireTime()));
        return vo;
    }

    /** 时间统一 yyyy-MM-dd HH:mm:ss；null 保持 null（前端判空，不显示 1970） */
    public static String format(LocalDateTime time) {
        return time == null ? null : DATE_TIME.format(time);
    }

    /** 金额统一两位小数字符串；null 视作 0.00，避免前端拿到 null 自己兜底 */
    public static String money(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
