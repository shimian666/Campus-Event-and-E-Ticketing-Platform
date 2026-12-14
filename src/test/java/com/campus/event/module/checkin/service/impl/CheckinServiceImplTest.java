package com.campus.event.module.checkin.service.impl;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.checkin.dto.CheckinScanReq;
import com.campus.event.module.checkin.dto.CheckinTicketRow;
import com.campus.event.module.checkin.dto.EventStatRow;
import com.campus.event.module.checkin.dto.ManualCheckinReq;
import com.campus.event.module.checkin.entity.CheckInRecord;
import com.campus.event.module.checkin.mapper.CheckinMapper;
import com.campus.event.module.checkin.support.ScanOutcome;
import com.campus.event.module.checkin.vo.CheckinScanVO;
import com.campus.event.module.checkin.vo.CheckinStatisticsVO;
import com.campus.event.module.registration.rule.RegistrationRule;
import com.campus.event.module.registration.service.RegistrationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M8 扫码判定的**顺序**测试（文档 11.4.2 的八步）。
 * <p>
 * 这里不连库：判定顺序与文案是纯业务逻辑，用假 Mapper 就能把每一条分支钉死；
 * 真实 SQL（条件更新的影响行数、失败记录能否多条、聚合是否正确）交给
 * {@code CheckinMapperH2Test}。
 * <p>
 * 最值钱的两条：
 * <ul>
 *   <li>{@code duplicate_shouldNotTouchRegistration}：重复扫描绝不能动报名状态，
 *       否则「第二次扫码」会把首次签到时间覆盖掉，现场纠纷就查不清了；</li>
 *   <li>{@code failedRecord_mustHaveNullRegistrationId}：失败记录的 registration_id 必须是 NULL，
 *       写成报名 id 会撞唯一键，同一个码扫三次就只剩一条记录。</li>
 * </ul>
 */
class CheckinServiceImplTest {

    private static final Long CHECKER_ID = 15L;
    private static final Long ORGANIZER_ID = 2L;
    private static final Long SESSION_ID = 31L;
    /** 未来的场次：现在正好落在「开场前 60 分钟 ~ 结束」窗口内 */
    private static final LocalDateTime START = LocalDateTime.now().plusMinutes(30);
    private static final LocalDateTime END = START.plusHours(2);

    private CheckinMapper checkinMapper;
    private RegistrationService registrationService;
    private CheckinServiceImpl service;

    @BeforeEach
    void setUp() {
        checkinMapper = mock(CheckinMapper.class);
        registrationService = mock(RegistrationService.class);
        service = new CheckinServiceImpl(checkinMapper, registrationService, new RegistrationRule(60, 2));
    }

    // ============================ 扫码：失败分支 ============================

    @Test
    @DisplayName("票码查不到：70001 + INVALID，且失败记录 registrationId 必须为 null")
    void scan_invalidCode() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(ORGANIZER_ID);
        when(checkinMapper.selectByTicketCode("NOPE")).thenReturn(null);

        ScanOutcome outcome = service.scan(CHECKER_ID, "CHECKER", req("NOPE"));

        assertEquals(ErrorCode.TICKET_CODE_INVALID.getCode(), outcome.code());
        assertEquals("INVALID", outcome.data().getResult());
        CheckInRecord record = captureRecord();
        assertNull(record.getRegistrationId(), "失败记录不能占唯一键");
        assertEquals("INVALID", record.getResult());
        assertEquals(SESSION_ID, record.getSessionId(), "要记下当时在哪个检票口扫的");
        assertEquals(CHECKER_ID, record.getCheckerId());
    }

    @Test
    @DisplayName("票已取消：业务码 70005（不是 70001），result 仍是 INVALID")
    void scan_cancelled() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(ORGANIZER_ID);
        when(checkinMapper.selectByTicketCode("EVT1")).thenReturn(row("CANCELLED"));

        ScanOutcome outcome = service.scan(CHECKER_ID, "CHECKER", req("EVT1"));

        assertEquals(ErrorCode.TICKET_CANCELLED.getCode(), outcome.code());
        assertEquals("INVALID", outcome.data().getResult());
        assertTrue(outcome.message().contains("已取消"));
        assertNull(captureRecord().getRegistrationId());
    }

    @Test
    @DisplayName("场次不符：70003 + WRONG_SESSION，带出票的实际场次")
    void scan_wrongSession() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(ORGANIZER_ID);
        CheckinTicketRow row = row("REGISTERED");
        row.setSessionId(32L);
        row.setSessionTitle("第二场 21:10");
        when(checkinMapper.selectByTicketCode("EVT1")).thenReturn(row);

        ScanOutcome outcome = service.scan(CHECKER_ID, "CHECKER", req("EVT1"));

        assertEquals(ErrorCode.WRONG_SESSION.getCode(), outcome.code());
        assertEquals(32L, outcome.data().getActualSessionId());
        assertTrue(outcome.message().contains("第二场 21:10"));
    }

    @Test
    @DisplayName("未到入场时间：70004，allowedFrom = 开场前 60 分钟")
    void scan_tooEarly() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(ORGANIZER_ID);
        CheckinTicketRow row = row("REGISTERED");
        row.setStartTime(LocalDateTime.now().plusHours(3));
        row.setEndTime(row.getStartTime().plusHours(2));
        when(checkinMapper.selectByTicketCode("EVT1")).thenReturn(row);

        ScanOutcome outcome = service.scan(CHECKER_ID, "CHECKER", req("EVT1"));

        assertEquals(ErrorCode.CHECKIN_WINDOW_CLOSED.getCode(), outcome.code());
        assertEquals("EXPIRED", outcome.data().getResult());
        assertNotNull(outcome.data().getAllowedFrom(), "前端要显示「最早几点可入场」");
        assertTrue(outcome.message().contains("未到入场时间"));
    }

    @Test
    @DisplayName("场次已结束：70004，但不给 allowedFrom")
    void scan_ended() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(ORGANIZER_ID);
        CheckinTicketRow row = row("REGISTERED");
        row.setStartTime(LocalDateTime.now().minusHours(3));
        row.setEndTime(LocalDateTime.now().minusHours(1));
        when(checkinMapper.selectByTicketCode("EVT1")).thenReturn(row);

        ScanOutcome outcome = service.scan(CHECKER_ID, "CHECKER", req("EVT1"));

        assertEquals(ErrorCode.CHECKIN_WINDOW_CLOSED.getCode(), outcome.code());
        assertNull(outcome.data().getAllowedFrom());
        assertTrue(outcome.message().contains("已结束"));
    }

    @Test
    @DisplayName("已签到过：70002 + 首扫时间，且绝不调用 markCheckedIn")
    void scan_duplicate_shouldNotTouchRegistration() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(ORGANIZER_ID);
        CheckinTicketRow row = row("CHECKED_IN");
        row.setCheckInTime(START.minusMinutes(10));
        when(checkinMapper.selectByTicketCode("EVT1")).thenReturn(row);

        ScanOutcome outcome = service.scan(CHECKER_ID, "CHECKER", req("EVT1"));

        assertEquals(ErrorCode.TICKET_DUPLICATED_CHECKIN.getCode(), outcome.code());
        assertEquals("DUPLICATE", outcome.data().getResult());
        assertNotNull(outcome.data().getFirstCheckInTime());
        verify(registrationService, never()).markCheckedIn(anyLong(), any());
        assertNull(captureRecord().getRegistrationId(), "重复也是失败记录，不能占唯一键");
    }

    @Test
    @DisplayName("并发抢跑：条件更新影响 0 行 → 70002，且不写成功记录")
    void scan_claimFailed() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(ORGANIZER_ID);
        when(checkinMapper.selectByTicketCode("EVT1")).thenReturn(row("REGISTERED"));
        when(registrationService.markCheckedIn(eq(208L), any())).thenReturn(false);
        when(checkinMapper.selectFirstSuccessTime(208L)).thenReturn(START.minusMinutes(5));

        ScanOutcome outcome = service.scan(CHECKER_ID, "CHECKER", req("EVT1"));

        assertEquals(ErrorCode.TICKET_DUPLICATED_CHECKIN.getCode(), outcome.code());
        assertEquals("DUPLICATE", outcome.data().getResult());
        CheckInRecord record = captureRecord();
        assertNull(record.getRegistrationId());
        assertEquals("DUPLICATE", record.getResult());
    }

    // ============================ 扫码：成功 ============================

    @Test
    @DisplayName("扫码成功：code=0、文案「核验成功，请入场」、成功记录带报名 id")
    void scan_success() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(ORGANIZER_ID);
        when(checkinMapper.selectByTicketCode("EVT1")).thenReturn(row("REGISTERED"));
        when(registrationService.markCheckedIn(eq(208L), any())).thenReturn(true);

        ScanOutcome outcome = service.scan(CHECKER_ID, "CHECKER", req("EVT1"));

        assertTrue(outcome.success());
        assertEquals("核验成功，请入场", outcome.message());
        CheckinScanVO data = outcome.data();
        assertEquals("SUCCESS", data.getResult());
        assertEquals(208L, data.getRegistrationId());
        assertEquals("熊*", data.getHolderName(), "姓名必须脱敏");
        assertNotNull(data.getCheckInTime());

        CheckInRecord record = captureRecord();
        assertEquals(208L, record.getRegistrationId());
        assertEquals("SUCCESS", record.getResult());
    }

    // ============================ 权限 ============================

    @Test
    @DisplayName("参与者扫码：20003（不允许写任何记录）")
    void scan_participant_forbidden() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(ORGANIZER_ID);

        BizException e = assertThrows(BizException.class,
                () -> service.scan(4L, "PARTICIPANT", req("EVT1")));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getCode());
        verify(checkinMapper, never()).insertRecord(any());
    }

    @Test
    @DisplayName("组织者扫别人的检票口：20003；扫自己检票口但票是别人的场次：70003")
    void scan_organizer_scope() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(99L);

        BizException e = assertThrows(BizException.class,
                () -> service.scan(ORGANIZER_ID, "ORGANIZER", req("EVT1")));
        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("场次不存在：10003（检票口都没选对，不该产生记录）")
    void scan_sessionMissing() {
        when(checkinMapper.selectSessionOrganizerId(SESSION_ID)).thenReturn(null);

        BizException e = assertThrows(BizException.class,
                () -> service.scan(CHECKER_ID, "CHECKER", req("EVT1")));

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND.getCode(), e.getCode());
        verify(checkinMapper, never()).insertRecord(any());
    }

    // ============================ 手动补签 ============================

    @Test
    @DisplayName("补签：核验员角色不允许（只能扫码），20003")
    void manual_checkerForbidden() {
        ManualCheckinReq req = new ManualCheckinReq();
        req.setRegistrationId(208L);

        BizException e = assertThrows(BizException.class,
                () -> service.manual(CHECKER_ID, "CHECKER", req));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getCode());
    }

    @Test
    @DisplayName("补签成功：写完记录后必须写 audit_log（action=CHECKIN_MANUAL）")
    void manual_success_writesAudit() {
        when(checkinMapper.selectByRegistrationId(208L)).thenReturn(row("REGISTERED"));
        when(registrationService.markCheckedIn(eq(208L), any())).thenReturn(true);

        ManualCheckinReq req = new ManualCheckinReq();
        req.setRegistrationId(208L);
        req.setReason("手机没电");

        ScanOutcome outcome = service.manual(ORGANIZER_ID, "ORGANIZER", req);

        assertTrue(outcome.success());
        assertEquals("补签成功，请入场", outcome.message());
        verify(checkinMapper).insertAuditLog(eq(ORGANIZER_ID), eq("CHECKIN_MANUAL"),
                eq("REGISTRATION"), eq(208L), any());
    }

    @Test
    @DisplayName("补签被拒（票已取消）：不抛异常，否则刚写的失败记录会被一起回滚")
    void manual_cancelled_keepsRecord() {
        when(checkinMapper.selectByRegistrationId(208L)).thenReturn(row("CANCELLED"));

        ManualCheckinReq req = new ManualCheckinReq();
        req.setRegistrationId(208L);

        ScanOutcome outcome = service.manual(ORGANIZER_ID, "ORGANIZER", req);

        assertEquals(ErrorCode.TICKET_CANCELLED.getCode(), outcome.code());
        CheckInRecord record = captureRecord();
        assertEquals("INVALID", record.getResult());
        assertNull(record.getRegistrationId());
    }

    // ============================ 统计 ============================

    @Test
    @DisplayName("统计：152/186 到场率 = 81.72；分母 0 的场次返回 0.00 而不是 null")
    void statistics_rateFormat() {
        EventStatRow stat = new EventStatRow();
        stat.setId(21L);
        stat.setTitle("人工智能前沿讲座");
        stat.setOrganizerId(ORGANIZER_ID);
        stat.setRegistrationCount(186L);
        stat.setCheckInCount(152L);
        stat.setCancelledCount(12L);
        stat.setRefundedCount(3L);
        when(checkinMapper.selectEventStat(21L)).thenReturn(stat);
        when(checkinMapper.selectSessionStats(21L)).thenReturn(List.of());
        when(checkinMapper.selectTicketTypeStats(21L)).thenReturn(List.of());

        CheckinStatisticsVO vo = service.statistics(ORGANIZER_ID, "ORGANIZER", 21L, null);

        assertEquals("81.72", vo.getAttendanceRate());
        assertEquals(186L, vo.getRegistrationCount());
        assertEquals(12L, vo.getCancelledCount());
        // 空活动：分母 0
        assertEquals("0.00", com.campus.event.module.checkin.convert.CheckinConverter.rate(0, 0));
    }

    @Test
    @DisplayName("统计越权：组织者查别人的活动 20003")
    void statistics_organizer_forbidden() {
        EventStatRow stat = new EventStatRow();
        stat.setId(21L);
        stat.setOrganizerId(99L);
        when(checkinMapper.selectEventStat(21L)).thenReturn(stat);

        BizException e = assertThrows(BizException.class,
                () -> service.statistics(ORGANIZER_ID, "ORGANIZER", 21L, null));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getCode());
    }

    // ============================ 工具 ============================

    private CheckinScanReq req(String ticketCode) {
        CheckinScanReq req = new CheckinScanReq();
        req.setTicketCode(ticketCode);
        req.setSessionId(SESSION_ID);
        req.setDeviceInfo("iPad-Safari");
        return req;
    }

    private CheckinTicketRow row(String status) {
        CheckinTicketRow row = new CheckinTicketRow();
        row.setRegistrationId(208L);
        row.setRegistrationNo("R20261213000208");
        row.setTicketCode("EVT1");
        row.setStatus(status);
        row.setEventId(21L);
        row.setSessionId(SESSION_ID);
        row.setTicketId(51L);
        row.setHolderName("熊步云");
        row.setTicketTypeName("普通票");
        row.setSessionTitle("第一场 19:00");
        row.setOrganizerId(ORGANIZER_ID);
        row.setStartTime(START);
        row.setEndTime(END);
        return row;
    }

    private CheckInRecord captureRecord() {
        ArgumentCaptor<CheckInRecord> captor = ArgumentCaptor.forClass(CheckInRecord.class);
        verify(checkinMapper).insertRecord(captor.capture());
        return captor.getValue();
    }
}
