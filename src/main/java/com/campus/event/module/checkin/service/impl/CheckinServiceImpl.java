package com.campus.event.module.checkin.service.impl;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.checkin.convert.CheckinConverter;
import com.campus.event.module.checkin.dto.CheckinRecordQueryReq;
import com.campus.event.module.checkin.dto.CheckinRecordRow;
import com.campus.event.module.checkin.dto.CheckinScanReq;
import com.campus.event.module.checkin.dto.CheckinTicketRow;
import com.campus.event.module.checkin.dto.EventStatRow;
import com.campus.event.module.checkin.dto.ManualCheckinReq;
import com.campus.event.module.checkin.dto.SessionStatRow;
import com.campus.event.module.checkin.dto.TicketTypeStatRow;
import com.campus.event.module.checkin.entity.CheckInRecord;
import com.campus.event.module.checkin.enums.CheckinResult;
import com.campus.event.module.checkin.mapper.CheckinMapper;
import com.campus.event.module.checkin.service.CheckinService;
import com.campus.event.module.checkin.support.CheckinCsv;
import com.campus.event.module.checkin.support.ScanOutcome;
import com.campus.event.module.checkin.vo.CheckinRecordVO;
import com.campus.event.module.checkin.vo.CheckinScanVO;
import com.campus.event.module.checkin.vo.CheckinStatisticsVO;
import com.campus.event.module.registration.rule.RegistrationRule;
import com.campus.event.module.registration.service.RegistrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;

/**
 * M8 现场核验实现（文档第 11 章）。
 * <p>
 * <b>判定顺序不能改</b>（文档 11.4.2）：码无效 → 已取消/已退 → 场次不符 → 时间窗 → 已签到 → 条件更新。
 * 顺序换一下语义就变了，例如先判签到再判场次，会把「拿错场的票来扫」误报成「重复签到」，
 * 现场就会有人被拦在门口说不清。
 * <p>
 * <b>并发靠三层，不靠 Java</b>：
 * <ol>
 *   <li>条件更新 {@code WHERE status='REGISTERED'} —— 影响 1 行的那个请求才算签到成功；</li>
 *   <li>唯一键 {@code uk_checkin_registration} —— 应用层判断有漏洞时的最后一道；</li>
 *   <li>失败记录 registration_id 写 NULL —— 让「同一张票扫了三次」能留三条痕迹。</li>
 * </ol>
 * <p>
 * 事务：扫码/补签是「更新报名 + 写记录」两步，必须同一事务；只读接口一律 readOnly。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckinServiceImpl implements CheckinService {

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private static final String ROLE_ADMIN = "ADMIN";
    private static final String ROLE_ORGANIZER = "ORGANIZER";
    private static final String ROLE_CHECKER = "CHECKER";

    private static final String STATUS_CHECKED_IN = "CHECKED_IN";
    private static final String STATUS_REFUNDED = "REFUNDED";
    /** 这两种状态的票码一律不允许入场（文档 11.4.2 步骤 2） */
    private static final Set<String> DEAD_STATUS = Set.of("CANCELLED", "REFUNDED");

    private static final String ACTION_CHECKIN_MANUAL = "CHECKIN_MANUAL";
    private static final String TARGET_REGISTRATION = "REGISTRATION";
    private static final String DEVICE_MANUAL = "MANUAL";

    private static final String MSG_SUCCESS = "核验成功，请入场";
    private static final String MSG_MANUAL_SUCCESS = "补签成功，请入场";

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final CheckinMapper checkinMapper;
    private final RegistrationService registrationService;
    private final RegistrationRule registrationRule;

    // ==================================================================
    // 扫码核验
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ScanOutcome scan(Long checkerId, String role, CheckinScanReq req) {
        LocalDateTime now = LocalDateTime.now();
        String ticketCode = req.getTicketCode().trim();

        // 权限先判「检票口归属」，再判票：站在别人的检票口上，扫什么都不该产生记录
        Long sessionOrganizerId = checkinMapper.selectSessionOrganizerId(req.getSessionId());
        if (sessionOrganizerId == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "场次不存在或已关闭");
        }
        requireSessionPermission(role, checkerId, sessionOrganizerId);

        CheckinTicketRow row = checkinMapper.selectByTicketCode(ticketCode);

        // ---------- 步骤 1：票码查不到 ----------
        if (row == null) {
            return reject(req, checkerId, CheckinResult.INVALID, ErrorCode.TICKET_CODE_INVALID,
                    ErrorCode.TICKET_CODE_INVALID.getMessage(), null);
        }

        // ---------- 步骤 2：已取消 / 已退票 ----------
        // 文档把这两种都归到 result=INVALID，但业务码必须分开（70005），
        // 否则用户看到「票码无效」会以为自己扫错了码，实际是票被退了。
        if (DEAD_STATUS.contains(row.getStatus())) {
            String message = STATUS_REFUNDED.equals(row.getStatus())
                    ? "该票已退票，无法入场"
                    : "该票已取消，无法入场";
            return reject(req, checkerId, CheckinResult.INVALID, ErrorCode.TICKET_CANCELLED, message, null);
        }

        // ---------- 步骤 3：场次不符 ----------
        if (!req.getSessionId().equals(row.getSessionId())) {
            CheckinScanVO data = new CheckinScanVO();
            data.setActualSessionId(row.getSessionId());
            data.setActualSessionTitle(row.getSessionTitle());
            String message = "该票属于「" + row.getSessionTitle() + "」，不属于当前场次";
            return reject(req, checkerId, CheckinResult.WRONG_SESSION, ErrorCode.WRONG_SESSION, message, data);
        }

        // ---------- 步骤 4：时间窗（开场前 N 分钟 ~ 场次结束） ----------
        ScanOutcome windowRejected = checkWindow(row, req, checkerId, now);
        if (windowRejected != null) {
            return windowRejected;
        }

        // ---------- 步骤 5：已经签过到 ----------
        if (STATUS_CHECKED_IN.equals(row.getStatus()) || row.getCheckInTime() != null) {
            return duplicate(req, checkerId, row, row.getCheckInTime());
        }

        // ---------- 步骤 6：条件更新，抢签到权 ----------
        boolean claimed = registrationService.markCheckedIn(row.getRegistrationId(), now);
        if (!claimed) {
            // 影响 0 行：另一个检票口在同一瞬间抢到了。按「已签到」处理，不覆盖对方的时间
            return duplicate(req, checkerId, row, firstCheckInTime(row.getRegistrationId(), null));
        }

        // ---------- 步骤 7：写成功记录 ----------
        try {
            insertRecord(ticketCode, row.getRegistrationId(), req.getSessionId(), checkerId,
                    CheckinResult.SUCCESS, MSG_SUCCESS, req.getDeviceInfo());
        } catch (DuplicateKeyException e) {
            // ---------- 步骤 8：唯一键兜底 ----------
            // 只有在「状态被人工改回 REGISTERED、但历史成功记录还在」这种被篡改的库上才会到这里。
            // 唯一键拒绝说明这人其实早已入场，宁可按 DUPLICATE 拦一次，也不能放第二个人进去；
            // 状态保持 CHECKED_IN 才是真实事实，所以这里不回滚它，只补一条失败痕迹。
            log.warn("核验撞唯一键，按重复处理 registrationId={} ticketCode={}",
                    row.getRegistrationId(), ticketCode);
            LocalDateTime first = firstCheckInTime(row.getRegistrationId(), row.getCheckInTime());
            writeFailRecord(ticketCode, req.getSessionId(), checkerId,
                    CheckinResult.DUPLICATE, duplicateMessage(first), req.getDeviceInfo());
            CheckinScanVO data = duplicateData(row, first);
            return ScanOutcome.fail(ErrorCode.TICKET_DUPLICATED_CHECKIN, duplicateMessage(first), data);
        }

        return ScanOutcome.success(MSG_SUCCESS, CheckinConverter.toSuccess(row, now));
    }

    /**
     * 时间窗判定（步骤 4）。
     *
     * @return null 表示窗口内、可以继续；非 null 表示已写失败记录并给出拒绝结论
     */
    private ScanOutcome checkWindow(CheckinTicketRow row, CheckinScanReq req, Long checkerId, LocalDateTime now) {
        if (row.getStartTime() == null || row.getEndTime() == null) {
            // 数据异常（库表 NOT NULL，理论上不会发生）：不拦人，但留一条记录便于追查
            log.warn("场次时间缺失，跳过时间窗校验 registrationId={} sessionId={}",
                    row.getRegistrationId(), row.getSessionId());
            return null;
        }
        LocalDateTime openTime = registrationRule.checkInOpenTime(row.getStartTime());
        if (now.isBefore(openTime)) {
            CheckinScanVO data = new CheckinScanVO();
            data.setAllowedFrom(CheckinConverter.format(openTime));
            String message = "未到入场时间，最早 " + HH_MM.format(openTime) + " 可入场";
            return reject(req, checkerId, CheckinResult.EXPIRED, ErrorCode.CHECKIN_WINDOW_CLOSED, message, data);
        }
        if (now.isAfter(row.getEndTime())) {
            String message = "该场次已结束，无法入场";
            return reject(req, checkerId, CheckinResult.EXPIRED, ErrorCode.CHECKIN_WINDOW_CLOSED, message, null);
        }
        return null;
    }

    // ==================================================================
    // 手动补签
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ScanOutcome manual(Long userId, String role, ManualCheckinReq req) {
        // 文档 11.3：手动补签只给 ORGANIZER 本人与 ADMIN；CHECKER 只能扫码，不能凭空补
        if (!ROLE_ADMIN.equals(role) && !ROLE_ORGANIZER.equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        CheckinTicketRow row = checkinMapper.selectByRegistrationId(req.getRegistrationId());
        if (row == null) {
            throw new BizException(ErrorCode.REGISTRATION_NOT_FOUND);
        }
        if (ROLE_ORGANIZER.equals(role) && !userId.equals(row.getOrganizerId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        LocalDateTime now = LocalDateTime.now();
        String reason = StringUtils.hasText(req.getReason()) ? req.getReason().trim() : null;
        String message = reason == null ? "手动补签" : "手动补签：" + reason;

        if (DEAD_STATUS.contains(row.getStatus())) {
            // 注意这里**不能抛异常**：抛出去会把刚写的失败记录一起回滚，
            // 现场就成了「补签被拒但查不到任何痕迹」。与扫码一样走返回值。
            String failMessage = "该票已取消或已退，不能补签";
            writeFailRecord(row.getTicketCode(), row.getSessionId(), userId,
                    CheckinResult.INVALID, failMessage, DEVICE_MANUAL);
            CheckinScanVO data = new CheckinScanVO();
            data.setResult(CheckinResult.INVALID.name());
            data.setRegistrationId(row.getRegistrationId());
            return ScanOutcome.fail(ErrorCode.TICKET_CANCELLED, failMessage, data);
        }
        if (STATUS_CHECKED_IN.equals(row.getStatus()) || row.getCheckInTime() != null) {
            return duplicateOnSession(row, userId, row.getSessionId(), row.getCheckInTime());
        }

        boolean claimed = registrationService.markCheckedIn(row.getRegistrationId(), now);
        if (!claimed) {
            return duplicateOnSession(row, userId, row.getSessionId(),
                    firstCheckInTime(row.getRegistrationId(), null));
        }

        try {
            insertRecord(row.getTicketCode(), row.getRegistrationId(), row.getSessionId(), userId,
                    CheckinResult.SUCCESS, message, DEVICE_MANUAL);
        } catch (DuplicateKeyException e) {
            log.warn("补签撞唯一键，按重复处理 registrationId={}", row.getRegistrationId());
            LocalDateTime first = firstCheckInTime(row.getRegistrationId(), row.getCheckInTime());
            writeFailRecord(row.getTicketCode(), row.getSessionId(), userId,
                    CheckinResult.DUPLICATE, duplicateMessage(first), DEVICE_MANUAL);
            CheckinScanVO data = duplicateData(row, first);
            return ScanOutcome.fail(ErrorCode.TICKET_DUPLICATED_CHECKIN, duplicateMessage(first), data);
        }

        writeAudit(row, userId, reason);

        return ScanOutcome.success(MSG_MANUAL_SUCCESS, CheckinConverter.toSuccess(row, now));
    }

    /**
     * 补签要留审计（文档 13.4.3 action=CHECKIN_MANUAL）。
     * <p>
     * 补签是唯一能「绕过扫码」把票变成已入场的入口，不写 audit_log 就等于现场没有对账依据。
     */
    private void writeAudit(CheckinTicketRow row, Long operatorId, String reason) {
        String detail = "{\"registrationNo\":\"" + safe(row.getRegistrationNo())
                + "\",\"ticketCode\":\"" + safe(row.getTicketCode())
                + "\",\"eventId\":" + row.getEventId()
                + ",\"reason\":\"" + safe(reason) + "\"}";
        checkinMapper.insertAuditLog(operatorId, ACTION_CHECKIN_MANUAL, TARGET_REGISTRATION,
                row.getRegistrationId(), detail);
    }

    // ==================================================================
    // 核验记录 / 统计 / 导出
    // ==================================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<CheckinRecordVO> records(Long userId, String role, CheckinRecordQueryReq req) {
        if (!isRecordViewer(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        int page = normalizePage(req.getPage());
        int size = normalizeSize(req.getSize());
        String result = normalizeResult(req.getResult());

        // ORGANIZER 的可见范围在 SQL 里强制收窄；CHECKER/ADMIN 传 null 表示不限制
        Long organizerId = ROLE_ORGANIZER.equals(role) ? userId : null;

        long total = checkinMapper.countRecords(req.getEventId(), req.getSessionId(), result, organizerId);
        if (total == 0) {
            return PageResult.empty(page, size);
        }
        int offset = (page - 1) * size;
        List<CheckinRecordRow> rows = checkinMapper.selectRecordPage(
                req.getEventId(), req.getSessionId(), result, organizerId, offset, size);
        return PageResult.of(CheckinConverter.toRecordList(rows), total, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckinStatisticsVO statistics(Long userId, String role, Long eventId, Long sessionId) {
        if (!isRecordViewer(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        Long resolvedEventId = resolveEventId(eventId, sessionId);

        EventStatRow stat = checkinMapper.selectEventStat(resolvedEventId);
        if (stat == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "活动不存在或已删除");
        }
        if (ROLE_ORGANIZER.equals(role) && !userId.equals(stat.getOrganizerId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        List<SessionStatRow> sessionStats = checkinMapper.selectSessionStats(resolvedEventId);
        List<TicketTypeStatRow> ticketTypeStats = checkinMapper.selectTicketTypeStats(resolvedEventId);
        return CheckinConverter.toStatistics(stat, sessionStats, ticketTypeStats);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCsv(Long userId, String role, Long eventId) {
        // 文档 11.3：导出只给 ORGANIZER 本人与 ADMIN——名单是个人信息，核验员不需要
        if (!ROLE_ADMIN.equals(role) && !ROLE_ORGANIZER.equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (eventId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "活动 id 不能为空");
        }
        EventStatRow stat = checkinMapper.selectEventStat(eventId);
        if (stat == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "活动不存在或已删除");
        }
        if (ROLE_ORGANIZER.equals(role) && !userId.equals(stat.getOrganizerId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        return CheckinCsv.build(checkinMapper.selectExportRows(eventId));
    }

    // ==================================================================
    // 内部工具
    // ==================================================================

    /** 核验角色：CHECKER 全局可核验；ORGANIZER 只限自己活动；ADMIN 全部 */
    private void requireSessionPermission(String role, Long userId, Long sessionOrganizerId) {
        if (ROLE_CHECKER.equals(role) || ROLE_ADMIN.equals(role)) {
            return;
        }
        if (ROLE_ORGANIZER.equals(role) && userId.equals(sessionOrganizerId)) {
            return;
        }
        throw new BizException(ErrorCode.FORBIDDEN);
    }

    private boolean isRecordViewer(String role) {
        return ROLE_CHECKER.equals(role) || ROLE_ORGANIZER.equals(role) || ROLE_ADMIN.equals(role);
    }

    private Long resolveEventId(Long eventId, Long sessionId) {
        if (eventId != null) {
            return eventId;
        }
        if (sessionId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "活动 id 与场次 id 至少给一个");
        }
        Long resolved = checkinMapper.selectEventIdBySession(sessionId);
        if (resolved == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "场次不存在或已删除");
        }
        return resolved;
    }

    /** 失败留痕：registration_id 一律 NULL，否则同票的第二次扫描会撞唯一键、记不下来 */
    private ScanOutcome reject(CheckinScanReq req, Long checkerId, CheckinResult result,
                               ErrorCode code, String message, CheckinScanVO data) {
        writeFailRecord(req.getTicketCode().trim(), req.getSessionId(), checkerId, result, message, req.getDeviceInfo());
        CheckinScanVO payload = data == null ? new CheckinScanVO() : data;
        payload.setResult(result.name());
        return ScanOutcome.fail(code, message, payload);
    }

    private ScanOutcome duplicate(CheckinScanReq req, Long checkerId, CheckinTicketRow row, LocalDateTime firstCheckInTime) {
        String message = duplicateMessage(firstCheckInTime);
        writeFailRecord(req.getTicketCode().trim(), req.getSessionId(), checkerId,
                CheckinResult.DUPLICATE, message, req.getDeviceInfo());
        return ScanOutcome.fail(ErrorCode.TICKET_DUPLICATED_CHECKIN, message,
                duplicateData(row, firstCheckInTime));
    }

    /** 补签场景没有 req，只能自己带 sessionId */
    private ScanOutcome duplicateOnSession(CheckinTicketRow row, Long checkerId, Long sessionId,
                                           LocalDateTime firstCheckInTime) {
        String message = duplicateMessage(firstCheckInTime);
        writeFailRecord(row.getTicketCode(), sessionId, checkerId, CheckinResult.DUPLICATE, message, DEVICE_MANUAL);
        return ScanOutcome.fail(ErrorCode.TICKET_DUPLICATED_CHECKIN, message,
                duplicateData(row, firstCheckInTime));
    }

    private CheckinScanVO duplicateData(CheckinTicketRow row, LocalDateTime firstCheckInTime) {
        CheckinScanVO data = new CheckinScanVO();
        data.setResult(CheckinResult.DUPLICATE.name());
        data.setRegistrationId(row.getRegistrationId());
        data.setFirstCheckInTime(CheckinConverter.format(firstCheckInTime));
        return data;
    }

    private String duplicateMessage(LocalDateTime firstCheckInTime) {
        return firstCheckInTime == null
                ? ErrorCode.TICKET_DUPLICATED_CHECKIN.getMessage()
                : "该票已于 " + HH_MM.format(firstCheckInTime) + " 核验入场";
    }

    /** 首扫时间：优先用 registration.check_in_time，缺失时回查记录表（状态可能被人工改回） */
    private LocalDateTime firstCheckInTime(Long registrationId, LocalDateTime fallback) {
        if (fallback != null) {
            return fallback;
        }
        return checkinMapper.selectFirstSuccessTime(registrationId);
    }

    private void writeFailRecord(String ticketCode, Long sessionId, Long checkerId,
                                 CheckinResult result, String message, String deviceInfo) {
        insertRecord(ticketCode, null, sessionId, checkerId, result, message, deviceInfo);
    }

    private void insertRecord(String ticketCode, Long registrationId, Long sessionId, Long checkerId,
                              CheckinResult result, String message, String deviceInfo) {
        CheckInRecord record = new CheckInRecord();
        record.setTicketCode(ticketCode);
        // 唯一键只允许成功记录占用——这是 schema 的意图，写在里层比写在每个调用点可靠
        record.setRegistrationId(result == CheckinResult.SUCCESS ? registrationId : null);
        record.setSessionId(sessionId);
        record.setCheckerId(checkerId);
        record.setResult(result.name());
        record.setMessage(message);
        record.setDeviceInfo(deviceInfo);
        checkinMapper.insertRecord(record);
    }

    private static int normalizePage(Integer page) {
        return (page == null || page < 1) ? DEFAULT_PAGE : page;
    }

    private static int normalizeSize(Integer size) {
        if (size == null || size < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }

    /** 结果过滤严格解析：写错要报 10001，不能静默当成「不筛选」让前端以为过滤生效了 */
    private static String normalizeResult(String result) {
        if (!StringUtils.hasText(result)) {
            return null;
        }
        CheckinResult parsed = CheckinResult.fromCode(result);
        if (parsed == null) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "结果只能是 SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION");
        }
        return parsed.name();
    }

    /** JSON 字符串里不能出现裸引号与反斜杠，否则 audit_log.detail 不是合法 JSON */
    private static String safe(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
