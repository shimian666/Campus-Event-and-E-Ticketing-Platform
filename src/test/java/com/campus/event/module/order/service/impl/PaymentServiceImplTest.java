package com.campus.event.module.order.service.impl;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.order.dto.OrderRow;
import com.campus.event.module.order.dto.PayOrderReq;
import com.campus.event.module.order.dto.PaymentCallbackReq;
import com.campus.event.module.order.dto.PaymentRow;
import com.campus.event.module.order.entity.PaymentRecord;
import com.campus.event.module.order.mapper.OrderMapper;
import com.campus.event.module.order.mapper.PaymentMapper;
import com.campus.event.module.order.vo.CallbackResultVO;
import com.campus.event.module.order.vo.PayResultVO;
import com.campus.event.module.registration.dto.PaidRegistrationCmd;
import com.campus.event.module.registration.dto.RegistrationTicket;
import com.campus.event.module.registration.service.RegistrationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M7 支付与回调的幂等语义测试（文档 10.4.2 / 10.4.3）。
 * <p>
 * 不连库：这里验的是「什么时候算重复、什么时候必须报错、报错之后有没有留下半截数据」。
 * 真实唯一键的行为（uk_pay_idem / uk_pay_active_order）由 {@code OrderMapperH2Test} 覆盖。
 * <p>
 * 最值钱的几条：
 * <ul>
 *   <li>{@code pay_amountMismatch}：前端改价必须 60005，不能按传进来的金额收；</li>
 *   <li>{@code pay_orderConflict_shouldRollback}：订单回填影响 0 行时必须抛异常，
 *       否则票已经签发了、订单还是 PENDING，用户拿着票却查不到订单；</li>
 *   <li>{@code callback_duplicated}：重复回调返回 code=0 且 duplicated=true，
 *       绝不报错（报错会让网关无限重试）；</li>
 *   <li>{@code callback_failed}：失败回调只留痕，不改订单状态。</li>
 * </ul>
 */
class PaymentServiceImplTest {

    private static final Long USER_ID = 15L;
    private static final Long ORDER_ID = 77L;

    private OrderMapper orderMapper;
    private PaymentMapper paymentMapper;
    private RegistrationService registrationService;
    private NoticeService noticeService;
    private PaymentServiceImpl service;

    @BeforeEach
    void setUp() {
        orderMapper = mock(OrderMapper.class);
        paymentMapper = mock(PaymentMapper.class);
        registrationService = mock(RegistrationService.class);
        noticeService = mock(NoticeService.class);
        service = new PaymentServiceImpl(orderMapper, paymentMapper, registrationService, noticeService);
    }

    // ============================ 模拟支付：失败分支 ============================

    @Test
    @DisplayName("支付：金额与订单金额不一致 → 60005（防前端改价）")
    void pay_amountMismatch() {
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(pendingOrder());

        BizException e = assertThrows(BizException.class,
                () -> service.pay(USER_ID, ORDER_ID, payReq("0.01")));

        assertEquals(ErrorCode.PAY_AMOUNT_MISMATCH.getCode(), e.getCode());
        verify(paymentMapper, never()).insertPayment(any());
    }

    @Test
    @DisplayName("支付：已支付 → 60004（不是 60002，前端文案不同）")
    void pay_alreadyPaid() {
        OrderRow row = pendingOrder();
        row.setStatus("PAID");
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(row);

        BizException e = assertThrows(BizException.class,
                () -> service.pay(USER_ID, ORDER_ID, payReq("68.00")));

        assertEquals(ErrorCode.ORDER_ALREADY_PAID.getCode(), e.getCode());
    }

    @Test
    @DisplayName("支付：状态仍是 PENDING 但已过 expire_time → 60003（定时任务可能还没跑到）")
    void pay_expiredByTime() {
        OrderRow row = pendingOrder();
        row.setExpireTime(LocalDateTime.now().minusSeconds(1));
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(row);

        BizException e = assertThrows(BizException.class,
                () -> service.pay(USER_ID, ORDER_ID, payReq("68.00")));

        assertEquals(ErrorCode.ORDER_EXPIRED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("支付：已取消的订单 → 60002 且带当前状态")
    void pay_cancelled() {
        OrderRow row = pendingOrder();
        row.setStatus("CANCELLED");
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(row);

        BizException e = assertThrows(BizException.class,
                () -> service.pay(USER_ID, ORDER_ID, payReq("68.00")));

        assertEquals(ErrorCode.ORDER_STATUS_INVALID.getCode(), e.getCode());
        assertTrue(e.getMessage().contains("CANCELLED"));
    }

    @Test
    @DisplayName("支付：不是本人的订单 → 20003（管理员也不能代付）")
    void pay_notOwner() {
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(pendingOrder());

        BizException e = assertThrows(BizException.class,
                () -> service.pay(999L, ORDER_ID, payReq("68.00")));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("支付：订单不存在 → 60001")
    void pay_notFound() {
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(null);

        BizException e = assertThrows(BizException.class,
                () -> service.pay(USER_ID, ORDER_ID, payReq("68.00")));

        assertEquals(ErrorCode.ORDER_NOT_FOUND.getCode(), e.getCode());
    }

    // ============================ 模拟支付：成功路径 ============================

    @Test
    @DisplayName("支付成功：流水 SUCCESS → 报名（用成交价、幂等键 ORDER:单号）→ 订单 PAID → 通知与审计")
    void pay_success() {
        stubPendingRow();
        when(paymentMapper.insertPayment(any())).thenAnswer(invocation -> {
            PaymentRecord record = invocation.getArgument(0);
            record.setId(301L);
            return 1;
        });
        when(paymentMapper.markSuccess(eq(301L), any())).thenReturn(1);
        when(registrationService.createForPaidOrder(any()))
                .thenReturn(new RegistrationTicket(209L, "R20261213000209", "EVT8M2N6R4TC9W1Z5", "REGISTERED"));
        when(orderMapper.markPaid(eq(ORDER_ID), anyString(), any(), eq(209L))).thenReturn(1);

        PayResultVO vo = service.pay(USER_ID, ORDER_ID, payReq("68.00"));

        assertEquals("PAID", vo.getStatus());
        assertNotNull(vo.getPayTime());
        assertNotNull(vo.getPaymentNo());
        assertEquals(209L, vo.getRegistration().getId());
        assertEquals("EVT8M2N6R4TC9W1Z5", vo.getRegistration().getTicketCode());

        ArgumentCaptor<PaidRegistrationCmd> cmdCaptor = ArgumentCaptor.forClass(PaidRegistrationCmd.class);
        verify(registrationService).createForPaidOrder(cmdCaptor.capture());
        PaidRegistrationCmd cmd = cmdCaptor.getValue();
        assertEquals(USER_ID, cmd.userId());
        assertEquals(52L, cmd.ticketId());
        assertEquals(0, new BigDecimal("68.00").compareTo(cmd.amount()), "报名金额必须取成交价");
        assertEquals("ORDER:O20261213220077", cmd.idemKey(), "一订单只能签发一张票");

        verify(paymentMapper).markSuccess(eq(301L), any());
        verify(orderMapper).markPaid(eq(ORDER_ID), eq("MOCK"), any(), eq(209L));
        verify(noticeService).sendRegisterSuccess(eq(USER_ID), eq(21L), eq("人工智能前沿讲座"));
        verify(orderMapper).insertAuditLog(eq(USER_ID), eq("ORDER_PAID"), eq("ORDER"), eq(ORDER_ID), anyString());
    }

    @Test
    @DisplayName("支付：订单回填影响 0 行（并发重复支付）→ 抛 60004，让整笔事务回滚")
    void pay_orderConflict_shouldRollback() {
        stubPendingRow();
        when(paymentMapper.insertPayment(any())).thenAnswer(invocation -> {
            PaymentRecord record = invocation.getArgument(0);
            record.setId(301L);
            return 1;
        });
        when(paymentMapper.markSuccess(eq(301L), any())).thenReturn(1);
        when(registrationService.createForPaidOrder(any()))
                .thenReturn(new RegistrationTicket(209L, "R00209", "EVT1", "REGISTERED"));
        when(orderMapper.markPaid(eq(ORDER_ID), anyString(), any(), eq(209L))).thenReturn(0);

        BizException e = assertThrows(BizException.class,
                () -> service.pay(USER_ID, ORDER_ID, payReq("68.00")));

        assertEquals(ErrorCode.ORDER_ALREADY_PAID.getCode(), e.getCode());
        // 关键：不回滚的话，票已经签发、订单还是 PENDING，用户拿着票查不到订单
        verify(noticeService, never()).sendRegisterSuccess(anyLong(), anyLong(), anyString());
    }

    // ============================ 回调：幂等 ============================

    @Test
    @DisplayName("回调：同一幂等键重复投递 → code=0 且 duplicated=true，不再写任何数据")
    void callback_duplicated() {
        PaymentRow existing = new PaymentRow();
        existing.setOrderId(ORDER_ID);
        existing.setStatus("SUCCESS");
        when(orderMapper.selectRowByNo("O20261213220077")).thenReturn(pendingOrder());
        when(paymentMapper.selectByIdempotencyKey("cb-1")).thenReturn(existing);

        CallbackResultVO vo = service.handleCallback(callbackReq(true, "68.00"));

        assertTrue(vo.isDuplicated());
        assertEquals(ORDER_ID, vo.getOrderId());
        verify(paymentMapper, never()).insertPayment(any());
    }

    @Test
    @DisplayName("回调：订单已是 PAID（不同幂等键）→ duplicated=true，不重复签发")
    void callback_orderAlreadyPaid() {
        OrderRow paid = pendingOrder();
        paid.setStatus("PAID");
        when(orderMapper.selectRowByNo("O20261213220077")).thenReturn(paid);
        when(paymentMapper.selectByIdempotencyKey("cb-1")).thenReturn(null);

        CallbackResultVO vo = service.handleCallback(callbackReq(true, "68.00"));

        assertTrue(vo.isDuplicated());
        verify(registrationService, never()).createForPaidOrder(any());
    }

    @Test
    @DisplayName("回调：金额不符 → 60005（订单状态不变）")
    void callback_amountMismatch() {
        when(orderMapper.selectRowByNo("O20261213220077")).thenReturn(pendingOrder());
        when(paymentMapper.selectByIdempotencyKey("cb-1")).thenReturn(null);

        BizException e = assertThrows(BizException.class,
                () -> service.handleCallback(callbackReq(true, "1.00")));

        assertEquals(ErrorCode.PAY_AMOUNT_MISMATCH.getCode(), e.getCode());
        verify(orderMapper, never()).markPaid(anyLong(), anyString(), any(), anyLong());
    }

    @Test
    @DisplayName("回调：失败结果只留一条 FAILED 流水，订单保持 PENDING（用户可重试）")
    void callback_failed() {
        when(orderMapper.selectRowByNo("O20261213220077")).thenReturn(pendingOrder());
        when(paymentMapper.selectByIdempotencyKey("cb-1")).thenReturn(null);

        CallbackResultVO vo = service.handleCallback(callbackReq(false, "68.00"));

        assertFalse(vo.isDuplicated());
        ArgumentCaptor<PaymentRecord> captor = ArgumentCaptor.forClass(PaymentRecord.class);
        verify(paymentMapper).insertPayment(captor.capture());
        assertEquals("FAILED", captor.getValue().getStatus());
        assertNotNull(captor.getValue().getFailReason());
        verify(orderMapper, never()).markPaid(anyLong(), anyString(), any(), anyLong());
    }

    @Test
    @DisplayName("回调：成功且首次 → 正常确认，duplicated=false")
    void callback_success() {
        when(orderMapper.selectRowByNo("O20261213220077")).thenReturn(pendingOrder());
        when(paymentMapper.selectByIdempotencyKey("cb-1")).thenReturn(null);
        when(paymentMapper.selectByPaymentNo("P-CB-1")).thenReturn(null);
        when(paymentMapper.insertPayment(any())).thenAnswer(invocation -> {
            PaymentRecord record = invocation.getArgument(0);
            record.setId(302L);
            return 1;
        });
        when(paymentMapper.markSuccess(eq(302L), any())).thenReturn(1);
        when(registrationService.createForPaidOrder(any()))
                .thenReturn(new RegistrationTicket(209L, "R00209", "EVT1", "REGISTERED"));
        when(orderMapper.markPaid(eq(ORDER_ID), eq("MOCK"), any(), eq(209L))).thenReturn(1);

        CallbackResultVO vo = service.handleCallback(callbackReq(true, "68.00"));

        assertFalse(vo.isDuplicated());
        assertEquals(ORDER_ID, vo.getOrderId());
        verify(paymentMapper).markSuccess(eq(302L), any());
        verify(orderMapper).markPaid(eq(ORDER_ID), eq("MOCK"), any(), eq(209L));
        verify(noticeService).sendRegisterSuccess(eq(USER_ID), eq(21L), anyString());
    }

    @Test
    @DisplayName("回调：订单已关闭（EXPIRED）却收到成功回调 → 60002 并留日志，不能强行改成 PAID")
    void callback_orderClosed() {
        OrderRow expired = pendingOrder();
        expired.setStatus("EXPIRED");
        when(orderMapper.selectRowByNo("O20261213220077")).thenReturn(expired);
        when(paymentMapper.selectByIdempotencyKey("cb-1")).thenReturn(null);

        BizException e = assertThrows(BizException.class,
                () -> service.handleCallback(callbackReq(true, "68.00")));

        assertEquals(ErrorCode.ORDER_STATUS_INVALID.getCode(), e.getCode());
    }

    @Test
    @DisplayName("回调：订单号查不到 → 60001（无法补单，只能让网关重试或人工介入）")
    void callback_orderNotFound() {
        when(orderMapper.selectRowByNo("NOPE")).thenReturn(null);

        PaymentCallbackReq req = callbackReq(true, "68.00");
        req.setOrderNo("NOPE");

        BizException e = assertThrows(BizException.class, () -> service.handleCallback(req));
        assertEquals(ErrorCode.ORDER_NOT_FOUND.getCode(), e.getCode());
    }

    // ============================ 工具 ============================

    /** selectRowById 第一次返回 PENDING，第二次（支付成功后重取）返回 PAID */
    private void stubPendingRow() {
        OrderRow pending = pendingOrder();
        OrderRow paid = pendingOrder();
        paid.setStatus("PAID");
        paid.setPayTime(LocalDateTime.now());
        paid.setPayChannel("MOCK");
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(pending, paid);
    }

    private OrderRow pendingOrder() {
        OrderRow row = new OrderRow();
        row.setId(ORDER_ID);
        row.setOrderNo("O20261213220077");
        row.setUserId(USER_ID);
        row.setEventId(21L);
        row.setSessionId(31L);
        row.setAmount(new BigDecimal("68.00"));
        row.setStatus("PENDING");
        row.setExpireTime(LocalDateTime.now().plusMinutes(10));
        row.setTicketTypeId(52L);
        row.setTicketTypeName("VIP 票");
        row.setEventTitle("人工智能前沿讲座");
        row.setSessionTitle("第一场 19:00");
        row.setStartTime(LocalDateTime.now().plusDays(3));
        return row;
    }

    private PayOrderReq payReq(String amount) {
        PayOrderReq req = new PayOrderReq();
        req.setAmount(new BigDecimal(amount));
        return req;
    }

    private PaymentCallbackReq callbackReq(boolean success, String amount) {
        PaymentCallbackReq req = new PaymentCallbackReq();
        req.setOrderNo("O20261213220077");
        req.setPaymentNo("P-CB-1");
        req.setIdempotencyKey("cb-1");
        req.setAmount(new BigDecimal(amount));
        req.setSuccess(success);
        req.setChannel("MOCK");
        req.setFailReason(success ? null : "银行卡余额不足");
        return req;
    }
}
