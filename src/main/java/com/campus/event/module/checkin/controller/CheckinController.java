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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "M8 现场核验", description = "扫码核验、核验记录、到场统计、导出与手动补签（文档第 11 章）")
@RestController
@RequestMapping("/api/checkin")
public class CheckinController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern(JacksonConfig.DATE_TIME_PATTERN);

    private final CheckinService checkinService;

    public CheckinController(CheckinService checkinService) {
        this.checkinService = checkinService;
    }

    @Operation(summary = "扫码核验",
            description = "按 ticketCode 找报名并写 check_in_record。失败也返回 HTTP 200，用 code 与 data.result 双重表达："
                    + "SUCCESS / DUPLICATE 重复 / INVALID 无效码 / EXPIRED 不在入场时间窗 / WRONG_SESSION 场次不符。"
                    + "入场窗由 checkin.early-minutes、checkin.late-minutes 配置。限 CHECKER / ORGANIZER / ADMIN。")
    @PostMapping("/scan")
    @RequireRole({UserRole.CHECKER, UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<CheckinScanVO> scan(@Valid @RequestBody CheckinScanRequest request) {
        return Result.ok(checkinService.scan(request), "核验成功，请入场");
    }

    @Operation(summary = "核验记录查询",
            description = "按活动、场次、结果与时间范围分页查询核验流水，按时间倒序。限 CHECKER / ORGANIZER / ADMIN。")
    @GetMapping("/records")
    @RequireRole({UserRole.CHECKER, UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<PageResult<CheckinRecordItemVO>> records(@ModelAttribute CheckinRecordQuery query) {
        return Result.ok(checkinService.records(query));
    }

    @Operation(summary = "到场统计",
            description = "按活动（可选场次）返回报名数、到场数、到场率与分场次、分票种明细，SQL 聚合完成。"
                    + "限 CHECKER / ORGANIZER / ADMIN。")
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
    @Operation(summary = "导出签到名单（CSV）",
            description = "返回 text/csv 文件流，UTF-8 + BOM，Content-Disposition 带文件名；不套统一 JSON 外壳。"
                    + "导出前校验活动归属。限 ORGANIZER 本人 / ADMIN。")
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

    @Operation(summary = "手动补签",
            description = "票码无法扫描时按报名 id 补签，写 CHECKER_MANUAL 审计；必须满足与扫码相同的场次时间窗与"
                    + "「一张票只核验一次」约束。限 ORGANIZER 本人 / ADMIN。")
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
