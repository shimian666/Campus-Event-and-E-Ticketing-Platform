package com.campus.event.module.checkin.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.util.Masker;
import com.campus.event.config.CheckinProperties;
import com.campus.event.config.JacksonConfig;
import com.campus.event.module.audit.enums.AuditAction;
import com.campus.event.module.audit.service.AuditService;
import com.campus.event.module.checkin.dto.CheckinRecordQuery;
import com.campus.event.module.checkin.dto.CheckinScanRequest;
import com.campus.event.module.checkin.dto.ManualCheckinRequest;
import com.campus.event.module.checkin.entity.CheckinRecord;
import com.campus.event.module.checkin.enums.CheckinResult;
import com.campus.event.module.checkin.mapper.CheckinRecordMapper;
import com.campus.event.module.checkin.service.CheckinService;
import com.campus.event.module.checkin.vo.CheckinEventBriefVO;
import com.campus.event.module.checkin.vo.CheckinExportRowVO;
import com.campus.event.module.checkin.vo.CheckinRecordItemVO;
import com.campus.event.module.checkin.vo.CheckinScanVO;
import com.campus.event.module.checkin.vo.CheckinSessionStatVO;
import com.campus.event.module.checkin.vo.CheckinStatisticsVO;
import com.campus.event.module.checkin.vo.ManualCheckinVO;
import com.campus.event.module.registration.enums.RegistrationStatus;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.CheckinTicketVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 现场核验实现（文档第 11 章）。
 *
 * <p>四个技术要点：
 * <ul>
 *   <li>判定顺序固定为 11.4.2 的 1—8 步。顺序决定返回哪个结果码，换序语义就变；</li>
 *   <li>失败记录一律 registration_id = NULL。写「匹配到的报名 id」会撞 uk_checkin_registration，
 *       让同一张票的第二次扫码记不下来，反而做不成「记录失败次数」；</li>
 *   <li>成功路径用 {@link TransactionTemplate}：状态更新与成功记录同生共死，
 *       而失败记录必须在事务外另写一条独立提交，否则异常一抛就跟着回滚；</li>
 *   <li>并发靠条件更新（WHERE status = 'REGISTERED'）判胜负，插入成功记录时
 *       uk_checkin_registration 再兜一道，极端并发下也不会出现两条 SUCCESS。</li>
 * </ul>
 */
@Service
public class CheckinServiceImpl implements CheckinService {

    /** 审计目标类型 */
    private static final String AUDIT_TARGET = "REGISTRATION";

    /** 手动补签的核验记录 device_info，与扫码设备区分开 */
    private static final String MANUAL_DEVICE = "MANUAL";

    /** 错误文案里的时间只显示到分钟，检票员不需要秒 */
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern(JacksonConfig.DATE_TIME_PATTERN);

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final String ZERO_RATE = "0.00";

    private final RegistrationService registrationService;
    private final CheckinRecordMapper checkinRecordMapper;
    private final AuditService auditService;
    private final CheckinProperties checkinProperties;
    private final TransactionTemplate transactionTemplate;

    public CheckinServiceImpl(RegistrationService registrationService,
                              CheckinRecordMapper checkinRecordMapper,
                              AuditService auditService,
                              CheckinProperties checkinProperties,
                              PlatformTransactionManager transactionManager) {
        this.registrationService = registrationService;
        this.checkinRecordMapper = checkinRecordMapper;
        this.auditService = auditService;
        this.checkinProperties = checkinProperties;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // ---------- 扫码核验 ----------

    @Override
    public CheckinScanVO scan(CheckinScanRequest request) {
        LoginUser checker = CurrentUser.require();
        String ticketCode = request.getTicketCode().trim();
        Long sessionId = request.getSessionId();
        String device = trimToNull(request.getDeviceInfo());
        long checkerId = checker.id();

        // 1. 票码查不到：INVALID / 70001
        CheckinTicketVO ticket = registrationService.findByTicketCode(ticketCode);
        if (ticket == null) {
            throw fail(ErrorCode.TICKET_CODE_INVALID, CheckinResult.INVALID, "票码无效，请核对",
                    ticketCode, sessionId, checkerId, device, vo -> {
                    });
        }
        requireScanScope(checker, ticket.getOrganizerId());

        // 2. 票已取消或已退：INVALID / 70005
        if (ticket.getStatus() == RegistrationStatus.CANCELLED
                || ticket.getStatus() == RegistrationStatus.REFUNDED) {
            throw fail(ErrorCode.TICKET_CANCELLED, CheckinResult.INVALID, "该票已取消或已退票，无法入场",
                    ticketCode, sessionId, checkerId, device, vo -> {
                    });
        }

        // 3. 场次不符：WRONG_SESSION / 70003
        if (!Objects.equals(ticket.getSessionId(), sessionId)) {
            throw fail(ErrorCode.WRONG_SESSION, CheckinResult.WRONG_SESSION,
                    "该票属于「" + nullSafe(ticket.getSessionTitle()) + "」，不属于当前场次",
                    ticketCode, sessionId, checkerId, device, vo -> {
                        vo.setActualSessionId(ticket.getSessionId());
                        vo.setActualSessionTitle(ticket.getSessionTitle());
                    });
        }

        // 4. 不在入场时间窗：EXPIRED / 70004
        LocalDateTime start = ticket.getSessionStart();
        LocalDateTime end = ticket.getSessionEnd();
        if (start == null || end == null) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "场次时间缺失，无法核验");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime allowedFrom = start.minusMinutes(checkinProperties.getEarlyMinutes());
        if (now.isBefore(allowedFrom)) {
            throw fail(ErrorCode.CHECKIN_WINDOW_CLOSED, CheckinResult.EXPIRED,
                    "未到入场时间，最早 " + CLOCK.format(allowedFrom) + " 可入场",
                    ticketCode, sessionId, checkerId, device, vo -> vo.setAllowedFrom(allowedFrom));
        }
        LocalDateTime allowedTo = end.plusMinutes(checkinProperties.getLateMinutes());
        if (now.isAfter(allowedTo)) {
            throw fail(ErrorCode.CHECKIN_WINDOW_CLOSED, CheckinResult.EXPIRED,
                    "场次已于 " + DATE_TIME.format(end) + " 结束，无法入场",
                    ticketCode, sessionId, checkerId, device, vo -> {
                    });
        }

        // 5. 已签到：DUPLICATE / 70002
        if (ticket.getStatus() == RegistrationStatus.CHECKED_IN || ticket.getCheckInTime() != null) {
            throw duplicate(ticketCode, sessionId, checkerId, device, ticket.getCheckInTime(), ticket);
        }

        // 6—8. 条件更新 + 写成功记录，撞唯一键按重复处理
        boolean success = checkIn(ticketCode, ticket.getRegistrationId(), sessionId, checkerId, device);
        if (!success) {
            CheckinTicketVO latest = registrationService.findByTicketCode(ticketCode);
            LocalDateTime first = latest == null ? null : latest.getCheckInTime();
            throw duplicate(ticketCode, sessionId, checkerId, device, first, ticket);
        }

        CheckinTicketVO latest = registrationService.findByTicketCode(ticketCode);
        CheckinScanVO vo = new CheckinScanVO();
        vo.setResult(CheckinResult.SUCCESS);
        vo.setRegistrationId(ticket.getRegistrationId());
        vo.setHolderName(Masker.name(ticket.getHolderName()));
        vo.setTicketTypeName(ticket.getTicketTypeName());
        vo.setSessionTitle(ticket.getSessionTitle());
        vo.setCheckInTime(latest == null ? LocalDateTime.now() : latest.getCheckInTime());
        return vo;
    }

    /**
     * 成功路径：改报名状态 + 写一条 SUCCESS 记录，同一事务。
     *
     * <p>撞 uk_checkin_registration 说明并发下另一台设备刚写入成功记录，
     * 本次状态更新随事务一起回滚，返回 false 由调用方按 DUPLICATE 处理。
     */
    private boolean checkIn(String ticketCode, Long registrationId, Long sessionId, long checkerId, String device) {
        try {
            Boolean done = transactionTemplate.execute(status -> {
                if (!registrationService.markCheckedIn(registrationId)) {
                    return false;
                }
                insertRecord(ticketCode, registrationId, sessionId, checkerId,
                        CheckinResult.SUCCESS, "核验成功，请入场", device);
                return true;
            });
            return Boolean.TRUE.equals(done);
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    /** 重复核验的失败返回：写失败记录（registration_id 为 NULL）并抛 70002。 */
    private BizException duplicate(String ticketCode, Long sessionId, long checkerId, String device,
                                   LocalDateTime firstCheckInTime, CheckinTicketVO ticket) {
        String message = firstCheckInTime == null
                ? "该票已核验，请勿重复入场"
                : "该票已于 " + CLOCK.format(firstCheckInTime) + " 核验入场";
        return fail(ErrorCode.TICKET_DUPLICATED_CHECKIN, CheckinResult.DUPLICATE, message,
                ticketCode, sessionId, checkerId, device, vo -> {
                    vo.setRegistrationId(ticket.getRegistrationId());
                    vo.setFirstCheckInTime(firstCheckInTime);
                });
    }

    /**
     * 统一的失败处理：先写一条失败记录（独立提交，不随异常回滚），再组装 200 + 非 0 code 的异常。
     *
     * @param customizer 按结果类型补 data 里的附加字段
     */
    private BizException fail(ErrorCode errorCode, CheckinResult result, String message,
                              String ticketCode, Long sessionId, long checkerId, String device,
                              Consumer<CheckinScanVO> customizer) {
        insertRecord(ticketCode, null, sessionId, checkerId, result, message, device);

        CheckinScanVO vo = new CheckinScanVO();
        vo.setResult(result);
        customizer.accept(vo);
        return BizException.withData(errorCode, message, vo);
    }

    private void insertRecord(String ticketCode, Long registrationId, Long sessionId, long checkerId,
                              CheckinResult result, String message, String deviceInfo) {
        CheckinRecord record = new CheckinRecord();
        record.setTicketCode(ticketCode);
        // 失败记录必须为 NULL：唯一键 uk_checkin_registration 只允许成功记录占位（文档 11.4.2）
        record.setRegistrationId(result == CheckinResult.SUCCESS ? registrationId : null);
        record.setSessionId(sessionId);
        record.setCheckerId(checkerId);
        record.setResult(result);
        record.setMessage(message);
        record.setDeviceInfo(deviceInfo);
        checkinRecordMapper.insert(record);
    }

    /** CHECKER 不限活动，组织者只能核验自己的活动，管理员全放行（文档 11.3 第 1 条）。 */
    private void requireScanScope(LoginUser checker, Long organizerId) {
        if (checker.isAdmin() || checker.is(UserRole.CHECKER)) {
            return;
        }
        if (checker.is(UserRole.ORGANIZER) && Objects.equals(organizerId, checker.id())) {
            return;
        }
        throw new BizException(ErrorCode.FORBIDDEN);
    }

    // ---------- 核验记录 ----------

    @Override
    public PageResult<CheckinRecordItemVO> records(CheckinRecordQuery query) {
        LoginUser user = CurrentUser.require();
        Long organizerFilter = null;
        if (user.is(UserRole.ORGANIZER)) {
            organizerFilter = user.id();
            if (query.getEventId() != null) {
                requireEventAccess(query.getEventId(), false);
            }
        }

        IPage<CheckinRecordItemVO> page = checkinRecordMapper.selectRecordPage(
                PageResult.toPage(query.getPage(), query.getSize()),
                query.getEventId(), query.getSessionId(), CheckinResult.parse(query.getResult()), organizerFilter);

        page.getRecords().forEach(item -> {
            // 失败记录没有持票人，Masker 会给「同学」，这里保持为空
            if (item.getHolderName() != null) {
                item.setHolderName(Masker.name(item.getHolderName()));
            }
        });
        return PageResult.of(page);
    }

    // ---------- 到场统计 ----------

    @Override
    public CheckinStatisticsVO statistics(Long eventId, Long sessionId) {
        CheckinEventBriefVO event = requireEventAccess(eventId, true);

        CheckinStatisticsVO vo = checkinRecordMapper.selectOverview(eventId, sessionId);
        if (vo == null) {
            // 活动刚建、一条报名都没有时聚合仍会返回一行；防御性兜底，避免 null 出参
            vo = new CheckinStatisticsVO();
            vo.setEventId(event.getId());
            vo.setEventTitle(event.getTitle());
        }
        vo.setAttendanceRate(rate(vo.getCheckInCount(), vo.getRegistrationCount()));

        List<CheckinSessionStatVO> bySession = checkinRecordMapper.selectSessionStats(eventId, sessionId);
        bySession.forEach(s -> s.setAttendanceRate(rate(s.getCheckInCount(), s.getRegistrationCount())));
        vo.setBySession(bySession);
        vo.setByTicketType(checkinRecordMapper.selectTicketTypeStats(eventId, sessionId));
        return vo;
    }

    // ---------- 导出 ----------

    @Override
    public List<CheckinExportRowVO> exportRows(Long eventId, Long sessionId) {
        requireEventAccess(eventId, false);
        return checkinRecordMapper.selectExportRows(eventId, sessionId);
    }

    // ---------- 手动补签 ----------

    @Override
    public ManualCheckinVO manual(ManualCheckinRequest request) {
        LoginUser user = CurrentUser.require();
        Long registrationId = request.getRegistrationId();

        CheckinTicketVO ticket = registrationService.findByRegistrationId(registrationId);
        if (ticket == null) {
            throw new BizException(ErrorCode.REGISTRATION_NOT_FOUND);
        }
        if (!user.isAdmin() && !Objects.equals(ticket.getOrganizerId(), user.id())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (ticket.getStatus() == RegistrationStatus.CANCELLED
                || ticket.getStatus() == RegistrationStatus.REFUNDED) {
            throw new BizException(ErrorCode.TICKET_CANCELLED, "该票已取消或已退票，不能补签");
        }
        if (ticket.getStatus() == RegistrationStatus.CHECKED_IN || ticket.getCheckInTime() != null) {
            String message = ticket.getCheckInTime() == null
                    ? "该票已核验，请勿重复签到"
                    : "该票已于 " + CLOCK.format(ticket.getCheckInTime()) + " 核验入场";
            throw BizException.withData(ErrorCode.TICKET_DUPLICATED_CHECKIN, message, manualOf(ticket, false));
        }

        String reason = trimToNull(request.getReason());
        String message = reason == null ? "手动补签" : "手动补签：" + reason;
        if (!manualCheckIn(ticket, user.id(), message, reason)) {
            CheckinTicketVO latest = registrationService.findByRegistrationId(registrationId);
            throw BizException.withData(ErrorCode.TICKET_DUPLICATED_CHECKIN, "该票已核验，请勿重复签到",
                    manualOf(latest == null ? ticket : latest, false));
        }

        CheckinTicketVO latest = registrationService.findByRegistrationId(registrationId);
        return manualOf(latest == null ? ticket : latest, true);
    }

    /**
     * 补签事务：改状态 + 写 SUCCESS 记录 + 写审计，三件事同生共死。
     * 审计跟着业务回滚，不会留下「日志说补签了、报名却没变」的记录。
     */
    private boolean manualCheckIn(CheckinTicketVO ticket, long operatorId, String message, String reason) {
        try {
            Boolean done = transactionTemplate.execute(status -> {
                if (!registrationService.markCheckedIn(ticket.getRegistrationId())) {
                    return false;
                }
                insertRecord(ticket.getTicketCode(), ticket.getRegistrationId(), ticket.getSessionId(),
                        operatorId, CheckinResult.SUCCESS, message, MANUAL_DEVICE);
                auditService.record(AuditAction.CHECKIN_MANUAL, AUDIT_TARGET, ticket.getRegistrationId(),
                        auditDetail(reason));
                return true;
            });
            return Boolean.TRUE.equals(done);
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    private ManualCheckinVO manualOf(CheckinTicketVO ticket, boolean changed) {
        ManualCheckinVO vo = new ManualCheckinVO();
        vo.setRegistrationId(ticket.getRegistrationId());
        vo.setRegistrationNo(ticket.getRegistrationNo());
        vo.setStatus(ticket.getStatus());
        vo.setCheckInTime(ticket.getCheckInTime());
        vo.setChanged(changed);
        return vo;
    }

    /** 审计 detail 是 JSON 字符串，原因里的引号换成单引号，避免拼出非法 JSON。 */
    private String auditDetail(String reason) {
        String safe = reason == null ? "" : reason.replace("\"", "'");
        return "{\"reason\":\"" + safe + "\"}";
    }

    // ---------- 权限与工具 ----------

    /**
     * 「ORGANIZER 本人 / ADMIN」以及「CHECKER 可看全部」的统一判定。
     *
     * @param allowChecker 记录查询、到场统计允许核验员跨活动查看；导出只给组织者本人与管理员
     */
    private CheckinEventBriefVO requireEventAccess(Long eventId, boolean allowChecker) {
        CheckinEventBriefVO event = checkinRecordMapper.selectEventBrief(eventId);
        if (event == null) {
            throw new BizException(ErrorCode.EVENT_NOT_FOUND);
        }
        LoginUser user = CurrentUser.require();
        if (user.isAdmin()) {
            return event;
        }
        if (allowChecker && user.is(UserRole.CHECKER)) {
            return event;
        }
        if (user.is(UserRole.ORGANIZER) && Objects.equals(event.getOrganizerId(), user.id())) {
            return event;
        }
        throw new BizException(ErrorCode.FORBIDDEN);
    }

    /** 到场率两位小数字符串；分母为 0 返回 "0.00"，不返回 null（文档 11.4.3）。 */
    private static String rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return ZERO_RATE;
        }
        return BigDecimal.valueOf(numerator)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP)
                .toPlainString();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
