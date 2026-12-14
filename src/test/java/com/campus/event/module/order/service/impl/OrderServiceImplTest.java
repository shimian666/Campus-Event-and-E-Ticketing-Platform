package com.campus.event.module.order.service.impl;

import com.campus.event.common.exception.BizDataException;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.order.dto.CreateOrderReq;
import com.campus.event.module.order.dto.ExpiredOrderRow;
import com.campus.event.module.order.dto.OrderItemRow;
import com.campus.event.module.order.dto.OrderQueryReq;
import com.campus.event.module.order.dto.OrderRow;
import com.campus.event.module.order.dto.TicketSaleRow;
import com.campus.event.module.order.entity.OrderItem;
import com.campus.event.module.order.entity.TicketOrder;
import com.campus.event.module.order.mapper.OrderMapper;
import com.campus.event.module.order.mapper.PaymentMapper;
import com.campus.event.module.order.support.OrderRule;
import com.campus.event.module.order.vo.OrderConflictVO;
import com.campus.event.module.order.vo.OrderCreateVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderSummaryVO;
import com.campus.event.module.registration.service.RegistrationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M7 订单判定与事务顺序的单元测试（文档 10.4.1 / 10.4.4 / 10.4.5）。
 * <p>
 * 不连库：校验分支、条件更新的判断、回补顺序都是纯业务逻辑，用假 Mapper 就能钉死；
 * 真实 SQL（生成列、唯一键、影响行数）交给 {@code OrderMapperH2Test}。
 * <p>
 * 最值钱的几条：
 * <ul>
 *   <li>{@code create_soldOut_shouldNotInsertOrder}：库存扣失败必须整笔停下，不能先写订单；</li>
 *   <li>{@code cancel_notPending}：非 PENDING 取消要报 60002 且**带上当前状态**（文档 16.7）；</li>
 *   <li>{@code refund_checkedIn}：已签到的票不能退款，这是「一票一用」的最后一道；</li>
 *   <li>{@code expire_onlyRestoresForAffectedRows}：影响 0 行的订单（刚被支付）绝不能回补库存，
 *       否则库存会凭空多出来一张。</li>
 * </ul>
 */
class OrderServiceImplTest {

    private static final Long USER_ID = 15L;
    private static final Long ORDER_ID = 77L;
    private static final Long SESSION_ID = 31L;
    private static final Long TICKET_ID = 52L;

    private OrderMapper orderMapper;
    private PaymentMapper paymentMapper;
    private RegistrationService registrationService;
    private NoticeService noticeService;
    private OrderRule orderRule;
    private OrderServiceImpl service;

    @BeforeEach
    void setUp() {
        orderMapper = mock(OrderMapper.class);
        paymentMapper = mock(PaymentMapper.class);
        registrationService = mock(RegistrationService.class);
        noticeService = mock(NoticeService.class);
        orderRule = new OrderRule(15);
        service = new OrderServiceImpl(orderMapper, paymentMapper, orderRule, registrationService, noticeService);
    }

    // ============================ 下单：校验分支 ============================

    @Test
    @DisplayName("免费票下单：40007，并指引到报名接口")
    void create_freeTicket() {
        when(orderMapper.selectSaleInfo(TICKET_ID)).thenReturn(sale("FREE", 0));

        BizException e = assertThrows(BizException.class, () -> service.create(USER_ID, req()));

        assertEquals(ErrorCode.TICKET_NOT_PAID.getCode(), e.getCode());
        assertTrue(e.getMessage().contains("/api/registrations"), "要给出正确入口，而不是只说不行");
        verify(orderMapper, never()).decreaseStock(anyLong());
    }

    @Test
    @DisplayName("票种不属于该场次：40005")
    void create_wrongSession() {
        TicketSaleRow sale = sale("PAID", 10);
        sale.setSessionId(99L);
        when(orderMapper.selectSaleInfo(TICKET_ID)).thenReturn(sale);

        BizException e = assertThrows(BizException.class, () -> service.create(USER_ID, req()));
        assertEquals(ErrorCode.TICKET_WRONG_SESSION.getCode(), e.getCode());
    }

    @Test
    @DisplayName("场次已关闭：30007")
    void create_sessionClosed() {
        TicketSaleRow sale = sale("PAID", 10);
        sale.setSessionStatus("CLOSED");
        when(orderMapper.selectSaleInfo(TICKET_ID)).thenReturn(sale);

        BizException e = assertThrows(BizException.class, () -> service.create(USER_ID, req()));
        assertEquals(ErrorCode.SESSION_NOT_OPEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("场次已开始：30008（不是「售罄」，用户需要知道是时间问题）")
    void create_sessionStarted() {
        TicketSaleRow sale = sale("PAID", 10);
        sale.setStartTime(LocalDateTime.now().minusMinutes(5));
        when(orderMapper.selectSaleInfo(TICKET_ID)).thenReturn(sale);

        BizException e = assertThrows(BizException.class, () -> service.create(USER_ID, req()));
        assertEquals(ErrorCode.SESSION_STARTED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("重复下单：60002 + data 里带已有订单的 id 与截止时间（前端要据此跳「继续支付」）")
    void create_duplicateOrder() {
        when(orderMapper.selectSaleInfo(TICKET_ID)).thenReturn(sale("PAID", 10));
        OrderRow active = order(78L, "PENDING", LocalDateTime.now().plusMinutes(8));
        when(orderMapper.selectActiveOrder(USER_ID, SESSION_ID)).thenReturn(active);

        BizDataException e = assertThrows(BizDataException.class, () -> service.create(USER_ID, req()));

        assertEquals(ErrorCode.ORDER_STATUS_INVALID.getCode(), e.getCode());
        OrderConflictVO data = (OrderConflictVO) e.getData();
        assertNotNull(data, "60002 必须带 payload，否则前端没有跳转入口");
        assertEquals(78L, data.getOrderId());
        assertNotNull(data.getExpireTime());
        verify(orderMapper, never()).decreaseStock(anyLong());
    }

    @Test
    @DisplayName("库存扣减失败：40002 售罄，且不能继续占名额、不能插订单")
    void create_soldOut() {
        when(orderMapper.selectSaleInfo(TICKET_ID)).thenReturn(sale("PAID", 0));
        when(orderMapper.decreaseStock(TICKET_ID)).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.create(USER_ID, req()));

        assertEquals(ErrorCode.TICKET_SOLD_OUT.getCode(), e.getCode());
        verify(orderMapper, never()).increaseBooked(anyLong());
        verify(orderMapper, never()).insertOrder(any());
    }

    @Test
    @DisplayName("名额占满：30007，且订单不能落库（否则用户会看到一笔买不进的单）")
    void create_quotaFull() {
        when(orderMapper.selectSaleInfo(TICKET_ID)).thenReturn(sale("PAID", 5));
        when(orderMapper.decreaseStock(TICKET_ID)).thenReturn(1);
        when(orderMapper.increaseBooked(SESSION_ID)).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.create(USER_ID, req()));

        assertEquals(ErrorCode.SESSION_NOT_OPEN.getCode(), e.getCode());
        verify(orderMapper, never()).insertOrder(any());
    }

    // ============================ 下单：成功路径 ============================

    @Test
    @DisplayName("下单成功：扣库存 → 占名额 → 写订单与明细快照 → expire_time = now + 15 分钟")
    void create_success() {
        when(orderMapper.selectSaleInfo(TICKET_ID)).thenReturn(sale("PAID", 5));
        when(orderMapper.decreaseStock(TICKET_ID)).thenReturn(1);
        when(orderMapper.increaseBooked(SESSION_ID)).thenReturn(1);
        when(orderMapper.insertOrder(any())).thenAnswer(invocation -> {
            TicketOrder order = invocation.getArgument(0);
            order.setId(ORDER_ID);
            return 1;
        });

        OrderCreateVO vo = service.create(USER_ID, req());

        assertEquals(ORDER_ID, vo.getId());
        assertEquals("PENDING", vo.getStatus());
        assertEquals("68.00", vo.getAmount(), "金额必须是两位小数字符串");
        assertEquals("VIP 票", vo.getTicketTypeName());
        assertNotNull(vo.getOrderNo());
        assertNotNull(vo.getServerTime());

        ArgumentCaptor<TicketOrder> orderCaptor = ArgumentCaptor.forClass(TicketOrder.class);
        verify(orderMapper).insertOrder(orderCaptor.capture());
        TicketOrder saved = orderCaptor.getValue();
        assertEquals(USER_ID, saved.getUserId());
        assertEquals(SESSION_ID, saved.getSessionId());
        assertEquals(0, new BigDecimal("68.00").compareTo(saved.getAmount()));
        // 15 分钟时限：允许几秒执行误差，用「未来 14~16 分钟之间」判断
        assertTrue(saved.getExpireTime().isAfter(LocalDateTime.now().plusMinutes(14)));
        assertTrue(saved.getExpireTime().isBefore(LocalDateTime.now().plusMinutes(16)));

        ArgumentCaptor<OrderItem> itemCaptor = ArgumentCaptor.forClass(OrderItem.class);
        verify(orderMapper).insertItem(itemCaptor.capture());
        OrderItem item = itemCaptor.getValue();
        assertEquals("VIP 票", item.getTicketName(), "明细是成交快照");
        assertEquals(1, item.getQuantity());
        assertEquals(0, new BigDecimal("68.00").compareTo(item.getSubtotal()));
    }

    // ============================ 取消 ============================

    @Test
    @DisplayName("取消：非 PENDING 报 60002，消息里必须带当前状态（文档 16.7）")
    void cancel_notPending() {
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(order(ORDER_ID, "PAID", null));
        when(orderMapper.updateStatus(ORDER_ID, "PENDING", "CANCELLED")).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.cancel(USER_ID, "PARTICIPANT", ORDER_ID));

        assertEquals(ErrorCode.ORDER_STATUS_INVALID.getCode(), e.getCode());
        assertTrue(e.getMessage().contains("PAID"), "错误信息要带当前状态与允许的前置状态");
        verify(orderMapper, never()).increaseStock(anyLong());
    }

    @Test
    @DisplayName("取消成功：回补库存与名额，订单状态 CANCELLED")
    void cancel_success() {
        OrderRow row = order(ORDER_ID, "PENDING", LocalDateTime.now().plusMinutes(5));
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(row);
        when(orderMapper.updateStatus(ORDER_ID, "PENDING", "CANCELLED")).thenReturn(1);
        when(orderMapper.selectItems(ORDER_ID)).thenReturn(List.of(item()));
        when(orderMapper.increaseStock(TICKET_ID)).thenReturn(1);
        when(orderMapper.decreaseBooked(SESSION_ID)).thenReturn(1);

        OrderSummaryVO vo = service.cancel(USER_ID, "PARTICIPANT", ORDER_ID);

        assertEquals("CANCELLED", vo.getStatus());
        assertFalse(vo.isCanPay());
        assertFalse(vo.isCanCancel());
        verify(orderMapper).increaseStock(TICKET_ID);
        verify(orderMapper).decreaseBooked(SESSION_ID);
    }

    @Test
    @DisplayName("别人的订单：20003（越权和不存在必须分开报）")
    void cancel_forbidden() {
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(order(ORDER_ID, "PENDING", null));

        BizException e = assertThrows(BizException.class,
                () -> service.cancel(999L, "PARTICIPANT", ORDER_ID));
        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("订单不存在：60001")
    void detail_notFound() {
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(null);

        BizException e = assertThrows(BizException.class,
                () -> service.detail(USER_ID, "PARTICIPANT", ORDER_ID));
        assertEquals(ErrorCode.ORDER_NOT_FOUND.getCode(), e.getCode());
    }

    // ============================ 退款 ============================

    @Test
    @DisplayName("退款：已签到（报名不是 REGISTERED）→ 50003，且一步都不写")
    void refund_checkedIn() {
        OrderRow row = order(ORDER_ID, "PAID", null);
        row.setRegistrationStatus("CHECKED_IN");
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(row);
        when(paymentMapper.countRefunded(ORDER_ID)).thenReturn(0L);

        BizException e = assertThrows(BizException.class,
                () -> service.refund(USER_ID, "PARTICIPANT", ORDER_ID, null));

        assertEquals(ErrorCode.REGISTRATION_STATUS_INVALID.getCode(), e.getCode());
        verify(orderMapper, never()).updateStatus(anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("退款：票种不可退 → 50004")
    void refund_notRefundable() {
        OrderRow row = order(ORDER_ID, "PAID", null);
        row.setRegistrationStatus("REGISTERED");
        row.setRefundable(0);
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(row);
        when(paymentMapper.countRefunded(ORDER_ID)).thenReturn(0L);

        BizException e = assertThrows(BizException.class,
                () -> service.refund(USER_ID, "PARTICIPANT", ORDER_ID, null));

        assertEquals(ErrorCode.REFUND_NOT_ALLOWED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("退款：场次已开场 → 50004（演出结束还能全额退，等于白看）")
    void refund_sessionStarted() {
        OrderRow row = order(ORDER_ID, "PAID", null);
        row.setRegistrationStatus("REGISTERED");
        row.setStartTime(LocalDateTime.now().minusMinutes(1));
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(row);
        when(paymentMapper.countRefunded(ORDER_ID)).thenReturn(0L);

        BizException e = assertThrows(BizException.class,
                () -> service.refund(USER_ID, "PARTICIPANT", ORDER_ID, null));

        assertEquals(ErrorCode.REFUND_NOT_ALLOWED.getCode(), e.getCode());
        assertTrue(e.getMessage().contains("已开场"));
    }

    @Test
    @DisplayName("退款：未支付订单 → 60002")
    void refund_notPaid() {
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(order(ORDER_ID, "PENDING", null));
        when(paymentMapper.countRefunded(ORDER_ID)).thenReturn(0L);

        BizException e = assertThrows(BizException.class,
                () -> service.refund(USER_ID, "PARTICIPANT", ORDER_ID, null));

        assertEquals(ErrorCode.ORDER_STATUS_INVALID.getCode(), e.getCode());
    }

    @Test
    @DisplayName("退款成功：订单→报名→流水→库存→名额五步齐全，并写审计与通知")
    void refund_success() {
        OrderRow row = order(ORDER_ID, "PAID", null);
        row.setRegistrationId(209L);
        row.setRegistrationStatus("REGISTERED");
        row.setTicketCode("EVT8M2N6R4TC9W1Z5");
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(row);
        when(paymentMapper.countRefunded(ORDER_ID)).thenReturn(0L);
        when(orderMapper.updateStatus(ORDER_ID, "PAID", "REFUNDED")).thenReturn(1);
        when(registrationService.markRefunded(eq(209L), any())).thenReturn(true);
        when(paymentMapper.markRefunded(ORDER_ID)).thenReturn(1);
        when(orderMapper.selectItems(ORDER_ID)).thenReturn(List.of(item()));
        when(orderMapper.increaseStock(TICKET_ID)).thenReturn(1);
        when(orderMapper.decreaseBooked(SESSION_ID)).thenReturn(1);
        when(paymentMapper.selectByOrderId(ORDER_ID)).thenReturn(List.of());

        OrderDetailVO vo = service.refund(USER_ID, "PARTICIPANT", ORDER_ID, "行程冲突");

        assertEquals("REFUNDED", vo.getStatus());
        assertEquals("REFUNDED", vo.getRegistrationStatus());
        verify(orderMapper).updateStatus(ORDER_ID, "PAID", "REFUNDED");
        verify(registrationService).markRefunded(eq(209L), any());
        verify(paymentMapper).markRefunded(ORDER_ID);
        verify(orderMapper).increaseStock(TICKET_ID);
        verify(orderMapper).decreaseBooked(SESSION_ID);
        verify(orderMapper).insertAuditLog(eq(USER_ID), eq("TICKET_REFUND"), eq("ORDER"),
                eq(ORDER_ID), anyString());
        verify(noticeService).sendRefund(eq(USER_ID), eq(21L), eq("68.00"));
    }

    @Test
    @DisplayName("退款：报名状态已变（同行另一请求先退）→ 抛异常回滚，不能只退订单")
    void refund_registrationConflict() {
        OrderRow row = order(ORDER_ID, "PAID", null);
        row.setRegistrationId(209L);
        row.setRegistrationStatus("REGISTERED");
        when(orderMapper.selectRowById(ORDER_ID)).thenReturn(row);
        when(paymentMapper.countRefunded(ORDER_ID)).thenReturn(0L);
        when(orderMapper.updateStatus(ORDER_ID, "PAID", "REFUNDED")).thenReturn(1);
        when(registrationService.markRefunded(eq(209L), any())).thenReturn(false);

        BizException e = assertThrows(BizException.class,
                () -> service.refund(USER_ID, "PARTICIPANT", ORDER_ID, null));

        assertEquals(ErrorCode.REGISTRATION_STATUS_INVALID.getCode(), e.getCode());
        verify(paymentMapper, never()).markRefunded(anyLong());
    }

    // ============================ 超时关单 ============================

    @Test
    @DisplayName("关单：只回补真正关闭掉的订单；影响 0 行（刚被支付）绝不能回补库存")
    void expire_onlyRestoresAffectedRows() {
        ExpiredOrderRow closed = expired(77L, "O77", 52L, SESSION_ID);
        ExpiredOrderRow raced = expired(78L, "O78", 52L, SESSION_ID);
        when(orderMapper.selectExpired(any(), anyInt())).thenReturn(List.of(closed, raced));
        when(orderMapper.updateStatus(77L, "PENDING", "EXPIRED")).thenReturn(1);
        when(orderMapper.updateStatus(78L, "PENDING", "EXPIRED")).thenReturn(0);

        int count = service.expireOverdue();

        assertEquals(1, count);
        // 只有 77 真正关单成功，所以库存与名额各回补一次；78 影响 0 行，一次都不能回补
        verify(orderMapper).increaseStock(52L);
        verify(orderMapper).decreaseBooked(SESSION_ID);
        verify(orderMapper, times(1)).updateStatus(77L, "PENDING", "EXPIRED");
        verify(orderMapper, times(1)).updateStatus(78L, "PENDING", "EXPIRED");
        // 通知只发给真正被关掉的 77；78 是「刚被支付」，给用户发「已超时关闭」就是假消息
        verify(noticeService, times(1)).sendOrderExpired(USER_ID, 21L, "O77");
        verify(noticeService, never()).sendOrderExpired(eq(USER_ID), eq(21L), eq("O78"));
    }

    @Test
    @DisplayName("关单：没有过期订单时不做任何写操作，也不发通知")
    void expire_nothingToDo() {
        when(orderMapper.selectExpired(any(), anyInt())).thenReturn(List.of());

        assertEquals(0, service.expireOverdue());
        verify(orderMapper, never()).updateStatus(anyLong(), anyString(), anyString());
        verify(noticeService, never()).sendOrderExpired(anyLong(), anyLong(), anyString());
    }

    // ============================ 查询 ============================

    @Test
    @DisplayName("我的订单：状态非法 → 10001（不静默当成「查全部」）")
    void myOrders_invalidStatus() {
        OrderQueryReq req = new OrderQueryReq();
        req.setStatus("WAITING");

        BizException e = assertThrows(BizException.class, () -> service.myOrders(USER_ID, req));
        assertEquals(ErrorCode.PARAM_INVALID.getCode(), e.getCode());
    }

    @Test
    @DisplayName("我的订单：total=0 时直接返回空页，不再查明细")
    void myOrders_empty() {
        when(orderMapper.countMy(USER_ID, null)).thenReturn(0L);

        var page = service.myOrders(USER_ID, new OrderQueryReq());

        assertEquals(0, page.getRecords().size());
        verify(orderMapper, never()).selectMyPage(anyLong(), any(), anyInt(), anyInt());
    }

    // ============================ 工具 ============================

    private CreateOrderReq req() {
        CreateOrderReq req = new CreateOrderReq();
        req.setSessionId(SESSION_ID);
        req.setTicketTypeId(TICKET_ID);
        return req;
    }

    private TicketSaleRow sale(String type, int availableStock) {
        TicketSaleRow sale = new TicketSaleRow();
        sale.setTicketTypeId(TICKET_ID);
        sale.setEventId(21L);
        sale.setSessionId(SESSION_ID);
        sale.setTicketName("VIP 票");
        sale.setTicketType(type);
        sale.setPrice(new BigDecimal("68.00"));
        sale.setTotalStock(50);
        sale.setAvailableStock(availableStock);
        sale.setRefundable(1);
        sale.setTicketStatus("ON_SALE");
        sale.setSessionStatus("OPEN");
        sale.setSessionTitle("第一场 19:00");
        sale.setStartTime(LocalDateTime.now().plusDays(3));
        sale.setEndTime(LocalDateTime.now().plusDays(3).plusHours(2));
        sale.setCapacity(100);
        sale.setBooked(40);
        sale.setEventStatus("PUBLISHED");
        sale.setEventTitle("人工智能前沿讲座");
        sale.setOrganizerId(2L);
        return sale;
    }

    private OrderRow order(Long id, String status, LocalDateTime expireTime) {
        OrderRow row = new OrderRow();
        row.setId(id);
        row.setOrderNo("O20261213220077");
        row.setUserId(USER_ID);
        row.setEventId(21L);
        row.setSessionId(SESSION_ID);
        row.setAmount(new BigDecimal("68.00"));
        row.setStatus(status);
        row.setExpireTime(expireTime);
        row.setEventTitle("人工智能前沿讲座");
        row.setSessionTitle("第一场 19:00");
        row.setVenueName("学术报告厅");
        row.setStartTime(LocalDateTime.now().plusDays(3));
        row.setEndTime(LocalDateTime.now().plusDays(3).plusHours(2));
        row.setTicketTypeId(TICKET_ID);
        row.setTicketTypeName("VIP 票");
        row.setUnitPrice(new BigDecimal("68.00"));
        row.setRefundable(1);
        row.setCreatedAt(LocalDateTime.now().minusMinutes(5));
        return row;
    }

    private OrderItemRow item() {
        OrderItemRow item = new OrderItemRow();
        item.setId(1L);
        item.setTicketId(TICKET_ID);
        item.setTicketName("VIP 票");
        item.setQuantity(1);
        item.setUnitPrice(new BigDecimal("68.00"));
        item.setSubtotal(new BigDecimal("68.00"));
        return item;
    }

    private ExpiredOrderRow expired(Long id, String orderNo, Long ticketId, Long sessionId) {
        ExpiredOrderRow row = new ExpiredOrderRow();
        row.setId(id);
        row.setOrderNo(orderNo);
        row.setUserId(USER_ID);
        row.setEventId(21L);
        row.setSessionId(sessionId);
        row.setTicketTypeId(ticketId);
        row.setExpireTime(LocalDateTime.now().minusMinutes(3));
        return row;
    }
}
