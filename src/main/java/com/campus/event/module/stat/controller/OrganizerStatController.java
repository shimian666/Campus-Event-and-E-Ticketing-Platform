package com.campus.event.module.stat.controller;

import com.campus.event.common.result.Result;
import com.campus.event.config.JacksonConfig;
import com.campus.event.module.stat.service.StatService;
import com.campus.event.module.stat.vo.EventStatisticsVO;
import com.campus.event.module.stat.vo.ExportRowVO;
import com.campus.event.module.stat.vo.OrganizerOverviewVO;
import com.campus.event.module.stat.vo.StockSummaryVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.RequireRole;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 组织者工作台接口，路径与文档附录 A 的 66—69 条对应。
 *
 * <p>角色判定分两层：这里的 @RequireRole 挡「不是组织者/管理员」，
 * Service 里的 requireEventAccess 挡「组织者查别人的活动」。两层都必要——
 * 只挡角色挡不住横向越权，只挡归属挡不住参与者直接访问。
 */
@RestController
@RequestMapping("/api/organizer")
public class OrganizerStatController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern(JacksonConfig.DATE_TIME_PATTERN);

    private final StatService statService;

    public OrganizerStatController(StatService statService) {
        this.statService = statService;
    }

    @GetMapping("/overview")
    @RequireRole(UserRole.ORGANIZER)
    public Result<OrganizerOverviewVO> overview() {
        return Result.ok(statService.organizerOverview());
    }

    @GetMapping("/events/{id}/statistics")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<EventStatisticsVO> statistics(@PathVariable Long id) {
        return Result.ok(statService.eventStatistics(id));
    }

    @GetMapping("/events/{id}/stock")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<StockSummaryVO> stock(@PathVariable Long id) {
        return Result.ok(statService.eventStock(id));
    }

    /**
     * CSV 导出（文档 13.4.2）。
     *
     * <p>三点必须照做：UTF-8 + BOM，否则 Excel 打开中文乱码；Content-Disposition attachment 带文件名；
     * 导出前校验活动归属（在 Service 里），避免越权导出他人名单。
     *
     * <p>返回 void 而不是 Result：响应体是文件，不能再包一层 JSON 外壳。
     * 归属校验失败时还没写任何字节，异常照常走 GlobalExceptionHandler 返回 JSON。
     */
    @GetMapping("/events/{id}/export")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public void export(@PathVariable Long id, HttpServletResponse response) throws IOException {
        List<ExportRowVO> rows = statService.exportRows(id);

        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"event_" + id + "_registrations.csv\"");

        StringBuilder csv = new StringBuilder();
        csv.append('\uFEFF');
        appendRow(csv, "报名单号", "票码", "姓名", "学号", "场次", "票种", "金额", "状态", "报名时间", "签到时间");
        for (ExportRowVO row : rows) {
            appendRow(csv,
                    row.getRegistrationNo(),
                    row.getTicketCode(),
                    row.getRealName(),
                    row.getStudentNo(),
                    row.getSessionTitle(),
                    row.getTicketName(),
                    money(row.getAmount()),
                    row.getStatus(),
                    time(row.getCreatedAt()),
                    time(row.getCheckInTime()));
        }

        response.getWriter().write(csv.toString());
        response.getWriter().flush();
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

    private static String money(BigDecimal amount) {
        return amount == null ? "0.00" : amount.setScale(JacksonConfig.MONEY_SCALE, RoundingMode.HALF_UP).toPlainString();
    }

    private static String time(LocalDateTime value) {
        return value == null ? "" : DATE_TIME.format(value);
    }
}
