package com.campus.event.module.checkin.convert;

import com.campus.event.module.checkin.dto.CheckinRecordRow;
import com.campus.event.module.checkin.dto.CheckinTicketRow;
import com.campus.event.module.checkin.dto.EventStatRow;
import com.campus.event.module.checkin.dto.SessionStatRow;
import com.campus.event.module.checkin.dto.TicketTypeStatRow;
import com.campus.event.module.checkin.vo.CheckinRecordVO;
import com.campus.event.module.checkin.vo.CheckinScanVO;
import com.campus.event.module.checkin.vo.CheckinStatisticsVO;
import com.campus.event.module.checkin.vo.SessionStatVO;
import com.campus.event.module.checkin.vo.TicketTypeStatVO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行对象 → VO（Controller 只看得到 VO）。
 * <p>
 * 三类格式化集中在这里，与 M6 的 RegistrationConverter 保持同一口径：
 * 时间 yyyy-MM-dd HH:mm:ss（文档 3.7）、到场率字符串两位小数、姓名脱敏「姓 + *」（文档 9.4.4）。
 */
public final class CheckinConverter {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private CheckinConverter() {
    }

    /** 核验成功卡片：持票人姓名脱敏，只给核验员看「是不是本人」，不暴露完整身份 */
    public static CheckinScanVO toSuccess(CheckinTicketRow row, LocalDateTime checkInTime) {
        CheckinScanVO vo = new CheckinScanVO();
        vo.setResult("SUCCESS");
        vo.setRegistrationId(row.getRegistrationId());
        vo.setHolderName(maskName(row.getHolderName()));
        vo.setTicketTypeName(row.getTicketTypeName());
        vo.setSessionTitle(row.getSessionTitle());
        vo.setCheckInTime(format(checkInTime));
        return vo;
    }

    public static List<CheckinRecordVO> toRecordList(List<CheckinRecordRow> rows) {
        return rows.stream().map(CheckinConverter::toRecord).collect(Collectors.toList());
    }

    public static CheckinRecordVO toRecord(CheckinRecordRow row) {
        CheckinRecordVO vo = new CheckinRecordVO();
        vo.setId(row.getId());
        vo.setTicketCode(row.getTicketCode());
        vo.setRegistrationId(row.getRegistrationId());
        vo.setEventId(row.getEventId());
        vo.setEventTitle(row.getEventTitle());
        vo.setSessionId(row.getSessionId());
        vo.setSessionTitle(row.getSessionTitle());
        vo.setHolderName(maskName(row.getHolderName()));
        vo.setResult(row.getResult());
        vo.setMessage(row.getMessage());
        // 核验人**不脱敏**：记录表的用途是追责（谁在几点把谁放进场），
        // 把操作人名字打成「校*」等于把追溯能力丢掉；持票人才是需要保护的隐私。
        vo.setCheckerName(row.getCheckerName());
        vo.setDeviceInfo(row.getDeviceInfo());
        vo.setCreatedAt(format(row.getCreatedAt()));
        return vo;
    }

    public static CheckinStatisticsVO toStatistics(EventStatRow eventStat,
                                                    List<SessionStatRow> sessionStats,
                                                    List<TicketTypeStatRow> ticketTypeStats) {
        CheckinStatisticsVO vo = new CheckinStatisticsVO();
        vo.setEventId(eventStat.getId());
        vo.setEventTitle(eventStat.getTitle());
        vo.setRegistrationCount(nullToZero(eventStat.getRegistrationCount()));
        vo.setCheckInCount(nullToZero(eventStat.getCheckInCount()));
        vo.setCancelledCount(nullToZero(eventStat.getCancelledCount()));
        vo.setRefundedCount(nullToZero(eventStat.getRefundedCount()));
        // 到场率分母为 0 时返回 "0.00" 而不是 null：前端直接 toString，null 会显示 NaN
        vo.setAttendanceRate(rate(vo.getCheckInCount(), vo.getRegistrationCount()));

        vo.setBySession(sessionStats.stream().map(CheckinConverter::toSessionStat).collect(Collectors.toList()));
        vo.setByTicketType(ticketTypeStats.stream().map(CheckinConverter::toTicketTypeStat).collect(Collectors.toList()));
        return vo;
    }

    private static SessionStatVO toSessionStat(SessionStatRow row) {
        SessionStatVO vo = new SessionStatVO();
        vo.setSessionId(row.getSessionId());
        vo.setTitle(row.getTitle());
        vo.setCapacity(row.getCapacity());
        vo.setBooked(row.getBooked());
        vo.setRegistrationCount(nullToZero(row.getRegistrationCount()));
        vo.setCheckInCount(nullToZero(row.getCheckInCount()));
        vo.setAttendanceRate(rate(vo.getCheckInCount(), vo.getRegistrationCount()));
        return vo;
    }

    private static TicketTypeStatVO toTicketTypeStat(TicketTypeStatRow row) {
        TicketTypeStatVO vo = new TicketTypeStatVO();
        vo.setTicketTypeId(row.getTicketTypeId());
        vo.setName(row.getName());
        vo.setRegistrationCount(nullToZero(row.getRegistrationCount()));
        vo.setCheckInCount(nullToZero(row.getCheckInCount()));
        return vo;
    }

    /**
     * 到场率 = 签到数 / 报名数 × 100，两位小数（文档 11.4.3）。
     * <p>
     * 用 BigDecimal 而不是 double：81.72 这种值用 double 拼字符串会出现 81.71999999999998。
     */
    public static String rate(long checkInCount, long registrationCount) {
        if (registrationCount <= 0) {
            return "0.00";
        }
        return BigDecimal.valueOf(checkInCount)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(registrationCount), 2, RoundingMode.HALF_UP)
                .toPlainString();
    }

    /** 姓名脱敏：只留姓，其余用 * 代替；单字姓名也补一个 *，避免等于没脱敏 */
    public static String maskName(String realName) {
        if (realName == null || realName.isBlank()) {
            return null;
        }
        String name = realName.trim();
        return name.charAt(0) + "*";
    }

    public static String format(LocalDateTime time) {
        return time == null ? null : DATE_TIME.format(time);
    }

    private static long nullToZero(Long value) {
        return value == null ? 0L : value;
    }
}
