package com.campus.event.module.registration.convert;

import com.campus.event.module.registration.dto.CheckinRecordBriefRow;
import com.campus.event.module.registration.dto.EventRegistrationRow;
import com.campus.event.module.registration.dto.RegistrationRow;
import com.campus.event.module.registration.rule.RegistrationRule;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import com.campus.event.module.registration.vo.RegistrationCreateVO;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.module.registration.vo.RegistrationItemVO;
import com.campus.event.module.registration.vo.TicketCheckinRecordVO;
import com.campus.event.module.registration.vo.TicketVO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行对象 → VO（Entity/VO 隔离，Controller 只看得到 VO）。
 * <p>
 * 四类格式化都在这里做，Service 只负责业务：
 * 时间 yyyy-MM-dd HH:mm:ss、金额两位小数字符串（文档 3.7，避免 JS 浮点误差）、
 * 姓名脱敏「姓 + *」（文档 9.4.4）、学号中段脱敏（文档 9.4.7）。
 */
public final class RegistrationConverter {

    /** 文档 3.7：出参时间统一 yyyy-MM-dd HH:mm:ss */
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private RegistrationConverter() {
    }

    public static RegistrationItemVO toItem(RegistrationRow row, RegistrationRule rule, LocalDateTime now) {
        RegistrationItemVO vo = new RegistrationItemVO();
        vo.setId(row.getId());
        vo.setRegistrationNo(row.getRegistrationNo());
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
        vo.setCheckInTime(format(row.getCheckInTime()));
        // 规则由服务端算好下发，前端不许自己按 status 推导
        vo.setCanCancel(rule.canCancel(row, now));
        vo.setCanCheckIn(rule.canCheckIn(row, now));
        return vo;
    }

    public static List<RegistrationItemVO> toItemList(List<RegistrationRow> rows,
                                                      RegistrationRule rule,
                                                      LocalDateTime now) {
        return rows.stream().map(row -> toItem(row, rule, now)).collect(Collectors.toList());
    }

    public static RegistrationDetailVO toDetail(RegistrationRow row, RegistrationRule rule, LocalDateTime now) {
        RegistrationDetailVO vo = new RegistrationDetailVO();
        vo.setId(row.getId());
        vo.setRegistrationNo(row.getRegistrationNo());
        vo.setEventId(row.getEventId());
        vo.setEventTitle(row.getEventTitle());
        vo.setCoverUrl(row.getCoverUrl());
        vo.setSessionId(row.getSessionId());
        vo.setSessionTitle(row.getSessionTitle());
        vo.setVenueName(row.getVenueName());
        vo.setStartTime(format(row.getStartTime()));
        vo.setEndTime(format(row.getEndTime()));
        vo.setTicketTypeId(row.getTicketId());
        vo.setTicketTypeName(row.getTicketTypeName());
        vo.setTicketType(row.getTicketType());
        vo.setAmount(money(row.getAmount()));
        vo.setStatus(row.getStatus());
        vo.setCheckInTime(format(row.getCheckInTime()));
        vo.setCancelledAt(format(row.getCancelledAt()));
        vo.setCreatedAt(format(row.getCreatedAt()));
        vo.setNotice(row.getEventNotice());
        vo.setQrcodeUrl(qrcodeUrl(row, rule));
        vo.setCanCancel(rule.canCancel(row, now));
        vo.setCanCheckIn(rule.canCheckIn(row, now));
        return vo;
    }

    public static TicketVO toTicket(RegistrationRow row, RegistrationRule rule) {
        boolean usable = rule.canViewQrcode(row.getStatus());
        TicketVO vo = new TicketVO();
        vo.setRegistrationId(row.getId());
        vo.setRegistrationNo(row.getRegistrationNo());
        // 已取消/已退票的票码一律不下发：票码不复用，避免流出的截图仍然有效
        vo.setTicketCode(usable ? row.getTicketCode() : null);
        vo.setHolderName(maskName(row.getRealName()));
        vo.setEventTitle(row.getEventTitle());
        vo.setSessionTitle(row.getSessionTitle());
        vo.setVenueName(row.getVenueName());
        vo.setStartTime(format(row.getStartTime()));
        vo.setEndTime(format(row.getEndTime()));
        vo.setTicketTypeName(row.getTicketTypeName());
        vo.setStatus(row.getStatus());
        vo.setNotice(row.getEventNotice());
        vo.setQrcodeUrl(qrcodeUrl(row, rule));
        return vo;
    }

    /**
     * 提交报名的响应（文档 9.4.1）。
     * <p>
     * 入参用 RegistrationRow 而不是「实体 + 取数行」：报名落库后统一再查一次详情，
     * 返回的就是库里的真实值（created_at 由数据库 DEFAULT 生成，Java 侧拿不到）。
     * 多一次主键查询换来「返回体与后续详情接口完全一致」，不会出现两处时间差几毫秒的问题。
     */
    public static RegistrationCreateVO toCreate(RegistrationRow row) {
        RegistrationCreateVO vo = new RegistrationCreateVO();
        vo.setId(row.getId());
        vo.setRegistrationNo(row.getRegistrationNo());
        vo.setTicketCode(row.getTicketCode());
        vo.setEventId(row.getEventId());
        vo.setEventTitle(row.getEventTitle());
        vo.setSessionId(row.getSessionId());
        vo.setSessionTitle(row.getSessionTitle());
        vo.setSessionStartTime(format(row.getStartTime()));
        vo.setTicketTypeId(row.getTicketId());
        vo.setTicketTypeName(row.getTicketTypeName());
        vo.setAmount(money(row.getAmount()));
        vo.setStatus(row.getStatus());
        vo.setCreatedAt(format(row.getCreatedAt()));
        return vo;
    }

    /** 名单项：姓名给全名（组织者现场对证件），学号中段脱敏 */
    public static EventRegistrationItemVO toEventItem(EventRegistrationRow row) {
        EventRegistrationItemVO vo = new EventRegistrationItemVO();
        vo.setId(row.getId());
        vo.setRegistrationNo(row.getRegistrationNo());
        vo.setTicketCode(row.getTicketCode());
        vo.setRealName(row.getRealName());
        vo.setStudentNo(maskStudentNo(row.getStudentNo()));
        vo.setSessionId(row.getSessionId());
        vo.setSessionTitle(row.getSessionTitle());
        vo.setStartTime(format(row.getStartTime()));
        vo.setTicketTypeName(row.getTicketTypeName());
        vo.setStatus(row.getStatus());
        vo.setCheckInTime(format(row.getCheckInTime()));
        vo.setCreatedAt(format(row.getCreatedAt()));
        return vo;
    }

    public static List<EventRegistrationItemVO> toEventItems(List<EventRegistrationRow> rows) {
        return rows.stream().map(RegistrationConverter::toEventItem).collect(Collectors.toList());
    }

    /** 核验记录：核验员姓名脱敏（对持票人来说核验员只是工作人员，没必要知道全名） */
    public static TicketCheckinRecordVO toCheckinRecord(CheckinRecordBriefRow row) {
        TicketCheckinRecordVO vo = new TicketCheckinRecordVO();
        vo.setId(row.getId());
        vo.setResult(row.getResult());
        vo.setMessage(row.getMessage());
        vo.setTicketCode(row.getTicketCode());
        vo.setCreatedAt(format(row.getCreatedAt()));
        vo.setCheckerName(maskName(row.getCheckerName()));
        return vo;
    }

    public static List<TicketCheckinRecordVO> toCheckinRecords(List<CheckinRecordBriefRow> rows) {
        return rows.stream().map(RegistrationConverter::toCheckinRecord).collect(Collectors.toList());
    }

    /** 二维码地址只在票码有效时下发，前端拿到 null 就不渲染「查看二维码」按钮 */
    private static String qrcodeUrl(RegistrationRow row, RegistrationRule rule) {
        return rule.canViewQrcode(row.getStatus())
                ? "/api/registrations/" + row.getId() + "/qrcode"
                : null;
    }

    /**
     * 姓名脱敏：只留姓，其余用 * 代替（文档 9.4.4「张*」）。
     * 单字姓名直接补 *，避免出现「张」这种等于没脱敏的结果。
     */
    private static String maskName(String realName) {
        if (realName == null || realName.isBlank()) {
            return null;
        }
        String name = realName.trim();
        return name.charAt(0) + "*";
    }

    /**
     * 学号脱敏：保留前 4 位与后 2 位，中间固定 4 个星号（文档 9.4.7「2023****34」）。
     * <p>
     * 保留后 2 位是有意的：现场点名时工作人员常靠学号尾号区分同名学生，
     * 全遮会让名单失去核对能力；前 4 位是年级，本身不敏感。
     */
    private static String maskStudentNo(String studentNo) {
        if (studentNo == null || studentNo.isBlank()) {
            return null;
        }
        String no = studentNo.trim();
        if (no.length() <= 6) {
            // 太短的串（非标准学号）全遮，避免「保留前 4 后 2」后等于原样输出
            return "*".repeat(no.length());
        }
        return no.substring(0, 4) + "****" + no.substring(no.length() - 2);
    }

    /** 金额统一两位小数字符串；null 按 0.00（免费票），不返回 "0" 这种会让前端显示异常的形态 */
    private static String money(BigDecimal amount) {
        return (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String format(LocalDateTime time) {
        return time == null ? null : DATE_TIME.format(time);
    }
}
