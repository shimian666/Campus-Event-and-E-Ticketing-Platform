package com.campus.event.module.checkin.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.checkin.dto.CheckinRecordQueryReq;
import com.campus.event.module.checkin.dto.CheckinScanReq;
import com.campus.event.module.checkin.dto.ManualCheckinReq;
import com.campus.event.module.checkin.service.CheckinService;
import com.campus.event.module.checkin.support.CheckinCsv;
import com.campus.event.module.checkin.support.ScanOutcome;
import com.campus.event.module.checkin.vo.CheckinRecordVO;
import com.campus.event.module.checkin.vo.CheckinScanVO;
import com.campus.event.module.checkin.vo.CheckinStatisticsVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * M8 现场核验接口（文档 11.3 的五个）。
 * <p>
 * Controller 只做「取当前用户 → 调 Service → 包外壳」。判定顺序、权限、事务全在 Service。
 * <p>
 * 两个与别处不同的点，都在这里钉死：
 * <ol>
 *   <li><b>扫码失败仍返回 HTTP 200</b>：{@code code} 与 {@code data.result} 双重表达（文档 11.4.1），
 *       所以这里用 {@code Result.of} 而不是抛异常——异常带不回 data.result。</li>
 *   <li><b>导出返回 CSV 二进制</b>：与二维码一样属于「非 JSON 外壳」的例外，
 *       必须带 BOM 与 Content-Disposition，否则 Excel 打开是乱码。</li>
 * </ol>
 */
@Tag(name = "M8 现场核验", description = "扫码核验、核验记录、到场统计、签到名单导出、手动补签")
@RestController
@RequestMapping("/api/checkin")
@RequiredArgsConstructor
public class CheckinController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final CheckinService checkinService;
    private final CurrentUser currentUser;

    @Operation(summary = "扫码核验", description = "成功 code=0；重复 70002、无效 70001、取消 70005、错场 70003、超时 70004，均 HTTP 200 且 data.result 有值")
    @PostMapping("/scan")
    public Result<CheckinScanVO> scan(@Valid @RequestBody CheckinScanReq req) {
        Long userId = currentUser.requireUserId();
        ScanOutcome outcome = checkinService.scan(userId, currentUser.roleOrNull(), req);
        return Result.of(outcome.code(), outcome.message(), outcome.data());
    }

    @Operation(summary = "核验记录分页", description = "可按活动/场次/结果筛选；ORGANIZER 只能看到自己活动的记录")
    @GetMapping("/records")
    public Result<PageResult<CheckinRecordVO>> records(CheckinRecordQueryReq req) {
        Long userId = currentUser.requireUserId();
        return Result.ok(checkinService.records(userId, currentUser.roleOrNull(), req));
    }

    @Operation(summary = "到场统计", description = "eventId 与 sessionId 至少给一个；到场率为字符串两位小数，分母为 0 返回 0.00")
    @GetMapping("/statistics")
    public Result<CheckinStatisticsVO> statistics(@RequestParam(value = "eventId", required = false) Long eventId,
                                                 @RequestParam(value = "sessionId", required = false) Long sessionId) {
        Long userId = currentUser.requireUserId();
        return Result.ok(checkinService.statistics(userId, currentUser.roleOrNull(), eventId, sessionId));
    }

    /**
     * 签到名单 CSV（文档 13.4.2）。
     * <p>
     * eventId 不加 required：缺参要让业务层返回 10001（统一外壳），
     * 而不是让 Spring 抛 MissingServletRequestParameterException 变成 90001。
     */
    @Operation(summary = "导出签到名单", description = "text/csv，UTF-8 带 BOM；含已取消与已退票，签到时间为空")
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@RequestParam(value = "eventId", required = false) Long eventId) {
        Long userId = currentUser.requireUserId();
        byte[] csv = checkinService.exportCsv(userId, currentUser.roleOrNull(), eventId);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + CheckinCsv.fileName(eventId) + "\"")
                .body(csv);
    }

    @Operation(summary = "手动补签", description = "ORGANIZER 本人 / ADMIN；跳过时间窗校验，写 check_in_record 与 audit_log")
    @PostMapping("/manual")
    public Result<CheckinScanVO> manual(@Valid @RequestBody ManualCheckinReq req) {
        Long userId = currentUser.requireUserId();
        ScanOutcome outcome = checkinService.manual(userId, currentUser.roleOrNull(), req);
        return Result.of(outcome.code(), outcome.message(), outcome.data());
    }
}
