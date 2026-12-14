package com.campus.event.module.registration.service.impl;

import com.campus.event.common.exception.BizDataException;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.registration.dto.CreateRegistrationReq;
import com.campus.event.module.registration.dto.PaidRegistrationCmd;
import com.campus.event.module.registration.dto.RegistrationRow;
import com.campus.event.module.registration.dto.RegistrationSaleRow;
import com.campus.event.module.registration.dto.RegistrationTicket;
import com.campus.event.module.registration.entity.Registration;
import com.campus.event.module.registration.mapper.RegistrationMapper;
import com.campus.event.module.registration.rule.RegistrationRule;
import com.campus.event.module.registration.vo.CancelRegistrationVO;
import com.campus.event.module.registration.vo.RegistrationCreateVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M6 写路径的单元测试：提交报名（文档 9.5）与取消报名（文档 9.6）。
 * <p>
 * 重点不是「成功时返回了什么」，而是<b>失败时停在哪一步</b>：
 * <ul>
 *   <li>扣库存失败必须<b>没有</b>占名额（否则名额被白白吃掉一个）；</li>
 *   <li>占名额失败必须抛异常让事务回滚（否则库存扣了但没报名）；</li>
 *   <li>幂等命中必须<b>不再扣任何东西</b>；</li>
 *   <li>付费票必须被拦在「取消」之外并带 orderId 指向退款。</li>
 * </ul>
 * 这些用 {@code verify(..., never())} 钉死，比断言返回值更能防回归。
 */
class RegistrationServiceImplTest {

    private RegistrationMapper registrationMapper;
    private NoticeService noticeService;
    private RegistrationServiceImpl service;

    @BeforeEach
    void setUp() {
        registrationMapper = mock(RegistrationMapper.class);
        noticeService = mock(NoticeService.class);
        service = new RegistrationServiceImpl(registrationMapper, new RegistrationRule(60, 2), noticeService);

        // Mockito 对包装类型返回「空值」而不是 null：Long 会拿到 0L。
        // 不显式 stub 成 null，前置查重会被误判成「已报名」，所有用例都会挂在 50001 上。
        // 生产代码里 MyBatis 查不到就是 null，所以这里只是还原真实语义。
        when(registrationMapper.selectActiveRegistrationId(anyLong(), anyLong())).thenReturn(null);
    }

    // ==================================================================
    // 提交报名
    // ==================================================================

    @Test
    @DisplayName("提交成功：扣库存 → 占名额 → 落库 → 发通知，返回体与文档 9.4.1 一致")
    void create_success() {
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(freeSale());
        when(registrationMapper.selectActiveRegistrationId(4L, 31L)).thenReturn(null);
        when(registrationMapper.decreaseStock(51L)).thenReturn(1);
        when(registrationMapper.increaseBooked(31L)).thenReturn(1);
        when(registrationMapper.countByDayPrefix(anyString())).thenReturn(207L);
        when(registrationMapper.insert(any(Registration.class))).thenAnswer(invocation -> {
            Registration registration = invocation.getArgument(0);
            registration.setId(208L);
            return 1;
        });
        when(registrationMapper.selectDetailById(208L)).thenReturn(detailRow());

        RegistrationCreateVO vo = service.create(4L, req(), "3f2a9c1e-7b44-4a11-9c2d-6f0e5b8a1d33");

        assertEquals(208L, vo.getId());
        assertEquals("R20261213000208", vo.getRegistrationNo());
        assertEquals("EVT7K3M9Q2XB5N8", vo.getTicketCode());
        assertEquals("人工智能前沿讲座", vo.getEventTitle());
        assertEquals("第一场 19:00", vo.getSessionTitle());
        // 时间按 yyyy-MM-dd HH:mm:ss 下发；这里用相对时间算期望值，避免测试随日期腐化
        assertEquals(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                        .format(LocalDateTime.now().plusDays(6).withHour(19).withMinute(0).withSecond(0).withNano(0)),
                vo.getSessionStartTime());
        assertEquals("普通票", vo.getTicketTypeName());
        assertEquals("0.00", vo.getAmount());
        assertEquals("REGISTERED", vo.getStatus());

        ArgumentCaptor<Registration> captor = ArgumentCaptor.forClass(Registration.class);
        verify(registrationMapper).insert(captor.capture());
        Registration saved = captor.getValue();
        assertEquals(1, saved.getQuantity(), "ck_reg_quantity_one 钉死为 1");
        assertEquals("3f2a9c1e-7b44-4a11-9c2d-6f0e5b8a1d33", saved.getIdempotencyKey());
        assertEquals("REGISTERED", saved.getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getAmount()), "免费票金额 0.00");

        // 顺序不可调换：先扣库存再占名额（文档 9.5 / 17.3 的死锁规避）
        var inOrder = org.mockito.Mockito.inOrder(registrationMapper);
        inOrder.verify(registrationMapper).decreaseStock(51L);
        inOrder.verify(registrationMapper).increaseBooked(31L);
        inOrder.verify(registrationMapper).insert(any(Registration.class));

        verify(noticeService).sendRegisterSuccess(4L, 21L, "人工智能前沿讲座");
    }

    @Test
    @DisplayName("幂等命中：直接返回首次结果，绝不再扣库存/占名额")
    void create_idempotentHit() {
        Registration exist = new Registration();
        exist.setId(208L);
        exist.setUserId(4L);
        when(registrationMapper.selectByIdempotencyKey("same-key")).thenReturn(exist);
        when(registrationMapper.selectDetailById(208L)).thenReturn(detailRow());

        RegistrationCreateVO vo = service.create(4L, req(), "same-key");

        assertEquals(208L, vo.getId());
        verify(registrationMapper, never()).decreaseStock(anyLong());
        verify(registrationMapper, never()).increaseBooked(anyLong());
        verify(registrationMapper, never()).insert(any(Registration.class));
        verify(noticeService, never()).sendRegisterSuccess(anyLong(), anyLong(), anyString());
    }

    @Test
    @DisplayName("幂等键属于别人：20003，不把别人的票返回")
    void create_idempotentKeyOfOthers() {
        Registration exist = new Registration();
        exist.setId(300L);
        exist.setUserId(15L);
        when(registrationMapper.selectByIdempotencyKey("stolen")).thenReturn(exist);

        BizException e = assertThrows(BizException.class, () -> service.create(4L, req(), "stolen"));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("售罄：扣库存影响 0 行 → 40002，且不再占名额")
    void create_soldOut() {
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(freeSale());
        when(registrationMapper.decreaseStock(51L)).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.create(4L, req(), null));

        assertEquals(ErrorCode.TICKET_SOLD_OUT.getCode(), e.getCode());
        verify(registrationMapper, never()).increaseBooked(anyLong());
        verify(registrationMapper, never()).insert(any(Registration.class));
    }

    @Test
    @DisplayName("名额已满：占名额影响 0 行 → 30007（库存扣减由事务回滚）")
    void create_seatFull() {
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(freeSale());
        when(registrationMapper.decreaseStock(51L)).thenReturn(1);
        when(registrationMapper.increaseBooked(31L)).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.create(4L, req(), null));

        assertEquals(ErrorCode.SESSION_NOT_OPEN.getCode(), e.getCode());
        assertTrue(e.getMessage().contains("名额已满"), "提示语要给出可操作的原因");
        verify(registrationMapper, never()).insert(any(Registration.class));
    }

    @Test
    @DisplayName("付费票走错接口：40007，data 里给出订单入口")
    void create_paidTicket() {
        RegistrationSaleRow sale = freeSale();
        sale.setTicketType("PAID");
        when(registrationMapper.selectSaleRow(31L, 52L)).thenReturn(sale);

        CreateRegistrationReq req = req();
        req.setTicketTypeId(52L);
        BizDataException e = assertThrows(BizDataException.class, () -> service.create(4L, req, null));

        assertEquals(ErrorCode.TICKET_NOT_PAID.getCode(), e.getCode());
        assertEquals(Map.of("orderPath", "/api/orders"), e.getData());
        verify(registrationMapper, never()).decreaseStock(anyLong());
    }

    @Test
    @DisplayName("前置查重命中：50001，不扣库存")
    void create_alreadyRegistered() {
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(freeSale());
        when(registrationMapper.selectActiveRegistrationId(4L, 31L)).thenReturn(208L);

        BizException e = assertThrows(BizException.class, () -> service.create(4L, req(), null));

        assertEquals(ErrorCode.ALREADY_REGISTERED.getCode(), e.getCode());
        verify(registrationMapper, never()).decreaseStock(anyLong());
    }

    @Test
    @DisplayName("撞 uk_reg_user_active_session（并发）：50001，不重试")
    void create_duplicateKeyActiveSession() {
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(freeSale());
        when(registrationMapper.decreaseStock(51L)).thenReturn(1);
        when(registrationMapper.increaseBooked(31L)).thenReturn(1);
        when(registrationMapper.countByDayPrefix(anyString())).thenReturn(1L);
        when(registrationMapper.insert(any(Registration.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry for key 'uk_reg_user_active_session'"));

        BizException e = assertThrows(BizException.class, () -> service.create(4L, req(), null));

        assertEquals(ErrorCode.ALREADY_REGISTERED.getCode(), e.getCode());
        verify(registrationMapper, times(1)).insert(any(Registration.class));
    }

    @Test
    @DisplayName("撞单号/票码：换号重试，第二次成功")
    void create_retryOnCodeConflict() {
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(freeSale());
        when(registrationMapper.decreaseStock(51L)).thenReturn(1);
        when(registrationMapper.increaseBooked(31L)).thenReturn(1);
        when(registrationMapper.countByDayPrefix(anyString())).thenReturn(1L);
        when(registrationMapper.insert(any(Registration.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry for key 'uk_reg_ticket_code'"))
                .thenAnswer(invocation -> {
                    Registration registration = invocation.getArgument(0);
                    registration.setId(210L);
                    return 1;
                });
        when(registrationMapper.selectDetailById(210L)).thenReturn(detailRow());

        service.create(4L, req(), null);

        verify(registrationMapper, times(2)).insert(any(Registration.class));
        // 库存只扣一次：重试的是插入语句，不是整个事务
        verify(registrationMapper, times(1)).decreaseStock(51L);
    }

    @Test
    @DisplayName("场次不存在：30005（票种 LEFT JOIN 为 null 才报 40001）")
    void create_sessionNotFound() {
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(null);

        BizException e = assertThrows(BizException.class, () -> service.create(4L, req(), null));

        assertEquals(ErrorCode.SESSION_NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    @DisplayName("票种不存在：40001")
    void create_ticketNotFound() {
        RegistrationSaleRow sale = freeSale();
        sale.setTicketId(null);
        when(registrationMapper.selectSaleRow(31L, 999L)).thenReturn(sale);

        CreateRegistrationReq req = req();
        req.setTicketTypeId(999L);
        BizException e = assertThrows(BizException.class, () -> service.create(4L, req, null));

        assertEquals(ErrorCode.TICKET_NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    @DisplayName("票种挂错场次：40005（不能报成「票种不存在」）")
    void create_wrongSession() {
        RegistrationSaleRow sale = freeSale();
        sale.setTicketSessionId(99L);
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(sale);

        BizException e = assertThrows(BizException.class, () -> service.create(4L, req(), null));

        assertEquals(ErrorCode.TICKET_WRONG_SESSION.getCode(), e.getCode());
    }

    @Test
    @DisplayName("场次已开始：30008")
    void create_sessionStarted() {
        RegistrationSaleRow sale = freeSale();
        sale.setStartTime(LocalDateTime.now().minusMinutes(1));
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(sale);

        BizException e = assertThrows(BizException.class, () -> service.create(4L, req(), null));

        assertEquals(ErrorCode.SESSION_STARTED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("活动未发布：30002")
    void create_eventNotPublished() {
        RegistrationSaleRow sale = freeSale();
        sale.setEventStatus("DRAFT");
        when(registrationMapper.selectSaleRow(31L, 51L)).thenReturn(sale);

        BizException e = assertThrows(BizException.class, () -> service.create(4L, req(), null));

        assertEquals(ErrorCode.EVENT_NOT_PUBLISHED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("幂等键超长：10001（不靠数据库截断）")
    void create_idempotencyKeyTooLong() {
        BizException e = assertThrows(BizException.class,
                () -> service.create(4L, req(), "x".repeat(65)));

        assertEquals(ErrorCode.PARAM_INVALID.getCode(), e.getCode());
        verify(registrationMapper, never()).selectSaleRow(anyLong(), anyLong());
    }

    // ==================================================================
    // 取消报名
    // ==================================================================

    @Test
    @DisplayName("取消失败-已签到：50003「已签到的票不支持取消」")
    void cancel_checkedIn() {
        RegistrationRow row = detailRow();
        row.setStatus("CHECKED_IN");
        when(registrationMapper.selectDetailById(208L)).thenReturn(row);

        BizException e = assertThrows(BizException.class, () -> service.cancel(4L, null, 208L));

        assertEquals(ErrorCode.REGISTRATION_STATUS_INVALID.getCode(), e.getCode());
        assertEquals("已签到的票不支持取消", e.getMessage());
        verify(registrationMapper, never()).markCancelled(anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("取消失败-付费票：50004，data 带 orderId 指向退款")
    void cancel_paidTicket() {
        RegistrationRow row = detailRow();
        row.setTicketType("PAID");
        when(registrationMapper.selectDetailById(208L)).thenReturn(row);
        when(registrationMapper.selectOrderIdByRegistration(208L)).thenReturn(77L);

        BizDataException e = assertThrows(BizDataException.class, () -> service.cancel(4L, null, 208L));

        assertEquals(ErrorCode.REFUND_NOT_ALLOWED.getCode(), e.getCode());
        assertEquals(Map.of("orderId", 77L), e.getData());
        verify(registrationMapper, never()).markCancelled(anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("取消失败-临近开场（距开场不足 2 小时）：50003，提示语带小时数")
    void cancel_withinDeadline() {
        RegistrationRow row = detailRow();
        row.setStartTime(LocalDateTime.now().plusMinutes(90));
        when(registrationMapper.selectDetailById(208L)).thenReturn(row);

        BizException e = assertThrows(BizException.class, () -> service.cancel(4L, null, 208L));

        assertEquals(ErrorCode.REGISTRATION_STATUS_INVALID.getCode(), e.getCode());
        assertTrue(e.getMessage().contains("2 小时"), "提示语要说明截止时间：" + e.getMessage());
    }

    @Test
    @DisplayName("取消失败-票种不可退：50004")
    void cancel_notRefundable() {
        RegistrationRow row = detailRow();
        row.setRefundable(0);
        when(registrationMapper.selectDetailById(208L)).thenReturn(row);

        BizException e = assertThrows(BizException.class, () -> service.cancel(4L, null, 208L));

        assertEquals(ErrorCode.REFUND_NOT_ALLOWED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("取消失败-不是本人也不是组织者/管理员：20003")
    void cancel_forbidden() {
        when(registrationMapper.selectDetailById(208L)).thenReturn(detailRow());

        BizException e = assertThrows(BizException.class, () -> service.cancel(15L, "PARTICIPANT", 208L));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("取消成功：条件更新带 userId，回补名额与库存各一次")
    void cancel_success() {
        when(registrationMapper.selectDetailById(208L)).thenReturn(detailRow());
        when(registrationMapper.markCancelled(eq(208L), eq(4L), any())).thenReturn(1);
        when(registrationMapper.decreaseBooked(31L)).thenReturn(1);
        when(registrationMapper.increaseStock(51L)).thenReturn(1);

        CancelRegistrationVO vo = service.cancel(4L, null, 208L);

        assertEquals("CANCELLED", vo.getStatus());
        assertTrue(vo.getReleasedSeat());
        assertTrue(vo.getReleasedStock());
        verify(registrationMapper).decreaseBooked(31L);
        verify(registrationMapper).increaseStock(51L);
    }

    @Test
    @DisplayName("取消成功-ADMIN 代取消：markCancelled 传 null userId（不拼 user_id 条件）")
    void cancel_byAdmin() {
        when(registrationMapper.selectDetailById(208L)).thenReturn(detailRow());
        when(registrationMapper.markCancelled(eq(208L), isNull(), any())).thenReturn(1);
        when(registrationMapper.decreaseBooked(31L)).thenReturn(1);
        when(registrationMapper.increaseStock(51L)).thenReturn(1);

        service.cancel(1L, "ADMIN", 208L);

        verify(registrationMapper).markCancelled(eq(208L), isNull(), any());
    }

    @Test
    @DisplayName("回补影响 0 行：取消仍成功，但 releasedStock/releasedSeat 如实为 false")
    void cancel_restoreMismatch() {
        when(registrationMapper.selectDetailById(208L)).thenReturn(detailRow());
        when(registrationMapper.markCancelled(eq(208L), eq(4L), any())).thenReturn(1);
        when(registrationMapper.decreaseBooked(31L)).thenReturn(0);
        when(registrationMapper.increaseStock(51L)).thenReturn(1);

        CancelRegistrationVO vo = service.cancel(4L, null, 208L);

        assertEquals("CANCELLED", vo.getStatus(), "取消本身已经成功");
        assertFalse(vo.getReleasedSeat(), "booked 已为 0：必须如实上报，不能假装正常");
        assertTrue(vo.getReleasedStock());
    }

    @Test
    @DisplayName("取消时状态已被并发改掉：markCancelled 影响 0 行 → 50003")
    void cancel_statusChangedConcurrently() {
        when(registrationMapper.selectDetailById(208L)).thenReturn(detailRow());
        when(registrationMapper.markCancelled(eq(208L), eq(4L), any())).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.cancel(4L, null, 208L));

        assertEquals(ErrorCode.REGISTRATION_STATUS_INVALID.getCode(), e.getCode());
        verify(registrationMapper, never()).decreaseBooked(anyLong());
    }

    // ==================================================================
    // M7 支付签发（原有）
    // ==================================================================

    @Test
    @DisplayName("签发成功：单号按 R+日期+6 位序号，票码 EVT+12 位，金额取成交价")
    void createForPaidOrder_success() {
        when(registrationMapper.countByDayPrefix(anyString())).thenReturn(208L);
        when(registrationMapper.insert(any(Registration.class))).thenAnswer(invocation -> {
            Registration registration = invocation.getArgument(0);
            registration.setId(209L);
            return 1;
        });

        RegistrationTicket ticket = service.createForPaidOrder(cmd());

        assertEquals(209L, ticket.id());
        assertTrue(ticket.registrationNo().startsWith("R"), "单号前缀必须是 R");
        assertEquals(15, ticket.registrationNo().length(), "R + 8 位日期 + 6 位序号");
        assertTrue(ticket.registrationNo().endsWith("000209"), "序号 = 当日已用数 + 1");
        assertTrue(ticket.ticketCode().startsWith("EVT"));
        assertEquals(15, ticket.ticketCode().length(), "EVT + 12 位 Base32");
        assertEquals("REGISTERED", ticket.status());

        ArgumentCaptor<Registration> captor = ArgumentCaptor.forClass(Registration.class);
        verify(registrationMapper).insert(captor.capture());
        Registration saved = captor.getValue();
        assertEquals(0, new BigDecimal("68.00").compareTo(saved.getAmount()), "付费票金额取订单成交价");
        assertEquals(1, saved.getQuantity(), "ck_reg_quantity_one 钉死为 1");
        assertEquals(15L, saved.getUserId());
        assertEquals("ORDER:O20261213220077", saved.getIdempotencyKey(), "一订单只能签发一张票");
        assertTrue(saved.getRegistrationNo().startsWith("R" + LocalDateTime.now().toLocalDate()
                .toString().replace("-", "")), "单号里的日期必须是今天");
    }

    @Test
    @DisplayName("撞单号/票码唯一键：换号重试，第二次成功")
    void createForPaidOrder_retryOnCodeConflict() {
        when(registrationMapper.countByDayPrefix(anyString())).thenReturn(1L);
        when(registrationMapper.insert(any(Registration.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry for key 'uk_reg_ticket_code'"))
                .thenAnswer(invocation -> {
                    Registration registration = invocation.getArgument(0);
                    registration.setId(210L);
                    return 1;
                });

        RegistrationTicket ticket = service.createForPaidOrder(cmd());

        assertEquals(210L, ticket.id());
        verify(registrationMapper, times(2)).insert(any(Registration.class));
    }

    @Test
    @DisplayName("撞 uk_reg_user_active_session：立刻 50001，不再重试（重试只会一直撞同一张键）")
    void createForPaidOrder_alreadyRegistered() {
        when(registrationMapper.countByDayPrefix(anyString())).thenReturn(1L);
        when(registrationMapper.insert(any(Registration.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry for key 'uk_reg_user_active_session'"));

        BizException e = assertThrows(BizException.class, () -> service.createForPaidOrder(cmd()));

        assertEquals(ErrorCode.ALREADY_REGISTERED.getCode(), e.getCode());
        verify(registrationMapper, times(1)).insert(any(Registration.class));
    }

    @Test
    @DisplayName("三次都撞号：90002（号段资源异常，不是业务问题）")
    void createForPaidOrder_exhausted() {
        when(registrationMapper.countByDayPrefix(anyString())).thenReturn(1L);
        when(registrationMapper.insert(any(Registration.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry for key 'uk_reg_no'"));

        BizException e = assertThrows(BizException.class, () -> service.createForPaidOrder(cmd()));

        assertEquals(ErrorCode.DB_ERROR.getCode(), e.getCode());
        verify(registrationMapper, times(3)).insert(any(Registration.class));
    }

    // ==================================================================
    // 造数
    // ==================================================================

    private CreateRegistrationReq req() {
        CreateRegistrationReq req = new CreateRegistrationReq();
        req.setSessionId(31L);
        req.setTicketTypeId(51L);
        return req;
    }

    /** 一张可报名的免费票：活动已发布、场次 OPEN、6 天后开场、在售卖窗口内 */
    private RegistrationSaleRow freeSale() {
        LocalDateTime start = LocalDateTime.now().plusDays(6).withHour(19).withMinute(0).withSecond(0).withNano(0);
        RegistrationSaleRow sale = new RegistrationSaleRow();
        sale.setSessionId(31L);
        sale.setSessionTitle("第一场 19:00");
        sale.setStartTime(start);
        sale.setEndTime(start.plusHours(2));
        sale.setSessionStatus("OPEN");
        sale.setCapacity(100);
        sale.setBooked(10);
        sale.setEventId(21L);
        sale.setEventTitle("人工智能前沿讲座");
        sale.setEventStatus("PUBLISHED");
        sale.setOrganizerId(2L);
        sale.setTicketId(51L);
        sale.setTicketSessionId(31L);
        sale.setTicketTypeName("普通票");
        sale.setTicketType("FREE");
        sale.setPrice(BigDecimal.ZERO);
        sale.setTicketStatus("ON_SALE");
        sale.setSaleStart(LocalDateTime.now().minusDays(1));
        sale.setSaleEnd(LocalDateTime.now().plusDays(5));
        sale.setAvailableStock(90);
        sale.setRefundable(1);
        return sale;
    }

    /** 落库后回查到的详情（也是取消路径的入参） */
    private RegistrationRow detailRow() {
        LocalDateTime start = LocalDateTime.now().plusDays(6).withHour(19).withMinute(0).withSecond(0).withNano(0);
        RegistrationRow row = new RegistrationRow();
        row.setId(208L);
        row.setRegistrationNo("R20261213000208");
        row.setTicketCode("EVT7K3M9Q2XB5N8");
        row.setUserId(4L);
        row.setEventId(21L);
        row.setEventTitle("人工智能前沿讲座");
        row.setOrganizerId(2L);
        row.setSessionId(31L);
        row.setSessionTitle("第一场 19:00");
        row.setStartTime(start);
        row.setEndTime(start.plusHours(2));
        row.setTicketId(51L);
        row.setTicketTypeName("普通票");
        row.setTicketType("FREE");
        row.setRefundable(1);
        row.setAmount(BigDecimal.ZERO);
        row.setStatus("REGISTERED");
        row.setCreatedAt(LocalDateTime.of(2026, 12, 13, 20, 40, 12));
        return row;
    }

    private PaidRegistrationCmd cmd() {
        return new PaidRegistrationCmd(15L, 21L, 31L, 52L, new BigDecimal("68.00"),
                "ORDER:O20261213220077");
    }
}
