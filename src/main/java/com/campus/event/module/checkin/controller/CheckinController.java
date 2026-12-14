package com.campus.event.module.checkin.controller;

import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.config.JacksonConfig;
import com.campus.event.module.checkin.dto.CheckinRecordQuery;
import com.campus.event.module.checkin.dto.CheckinScanRequest;
import com.campus.event.module.checkin.dto.ManualCheckinRequest;
import com.campus.event.module.checkin.service.CheckinService;
import com.campus.event.module.checkin.vo.CheckinExportRowVO;
import com.campus.event.module.checkin.vo.CheckinRecordItemVO;
import com.campus.event.module.checkin.vo.CheckinScanVO;
import com.campus.event.module.checkin.vo.CheckinStatisticsVO;
import com.campus.event.module.checkin.vo.ManualCheckinVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.RequireRole;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 现场核验接口，路径与文档 11.3 的接口清单一一对应。
 *
 * <p>三点约定：
 * <ul>
 *   <li>核验失败也返回 HTTP 200，用 code 与 data.result 双重表达（文档 11.4.1）。
 *       失败由 Service 抛 BizException，data 照样带 CheckinScanVO，
 *       前端因此不需要区分「网络错误」与「业务失败」两套逻辑；</li>
 *   <li>角色判定分两层：这里的 @RequireRole 挡「不是核验员/组织者/管理员」，
 *       Service 里的归属校验挡「组织者核验别人的活动」；</li>
 *   <li>导出返回文件流，不套统一 JSON 外壳；归属校验失败时还没写任何字节，异常照常返回 JSON。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/checkin")
public class CheckinController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern(JacksonConfig.DATE_TIME_PATTERN);

    private final CheckinService checkinService;

    public CheckinController(CheckinService checkinService) {
        this.checkinService = checkinService;
    }

    @PostMapping("/scan")
    @RequireRole({UserRole.CHECKER, UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<CheckinScanVO> scan(@Valid @RequestBody CheckinScanRequest request) {
        return Result.ok(checkinService.scan(request), "核验成功，请入场");
    }

    @GetMapping("/records")
    @RequireRole({UserRole.CHECKER, UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<PageResult<CheckinRecordItemVO>> records(@ModelAttribute CheckinRecordQuery query) {
        return Result.ok(checkinService.records(query));
    }

    @GetMapping("/statistics")
    @RequireRole({UserRole.CHECKER, UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<CheckinStatisticsVO> statistics(@RequestParam Long eventId,
                                                  @RequestParam(required = false) Long sessionId) {
        return Result.ok(checkinService.statistics(eventId, sessionId));
    }

    /**
     * 导出签到名单（文档 11.2「名单导出」）。
     *
     * <p>照 M10 导出的三条硬要求：UTF-8 + BOM（否则 Excel 中文乱码）、
     * Content-Disposition attachment 带文件名、导出前校验归属。
     */
    @GetMapping("/export")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public void export(@RequestParam Long eventId,
                       @RequestParam(required = false) Long sessionId,
                       HttpServletResponse response) throws IOException {
        List<CheckinExportRowVO> rows = checkinService.exportRows(eventId, sessionId);

        String fileName = sessionId == null
                ? "event_" + eventId + "_checkin.csv"
                : "session_" + sessionId + "_checkin.csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"");

        StringBuilder csv = new StringBuilder();
        csv.append('\uFEFF');
        appendRow(csv, "报名单号", "票码", "姓名", "学号", "场次", "票种", "报名状态", "签到时间");
        for (CheckinExportRowVO row : rows) {
            appendRow(csv,
                    row.getRegistrationNo(),
                    row.getTicketCode(),
                    row.getRealName(),
                    row.getStudentNo(),
                    row.getSessionTitle(),
                    row.getTicketTypeName(),
                    row.getStatus(),
                    time(row.getCheckInTime()));
        }

        response.getWriter().write(csv.toString());
        response.getWriter().flush();
    }

    @PostMapping("/manual")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<ManualCheckinVO> manual(@Valid @RequestBody ManualCheckinRequest request) {
        return Result.ok(checkinService.manual(request), "补签成功");
    }

    private static void appendRow(StringBuilder csv, String... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append(escape(cells[i]));
        }
        csv.append("\r\n");
    }

    /**
     * CSV 转义：含逗号、双引号或换行的值整体加引号，内部引号翻倍。
     * 姓名里出现逗号或学号被录成带引号的串时，Excel 才不会错列。
     */
    private static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        boolean needQuote = value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
        if (!needQuote) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private static String time(LocalDateTime value) {
        return value == null ? "" : DATE_TIME.format(value);
    }
}
