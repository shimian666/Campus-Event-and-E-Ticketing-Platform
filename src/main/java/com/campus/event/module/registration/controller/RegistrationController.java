package com.campus.event.module.registration.controller;

import com.campus.event.common.constant.BizConstants;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.registration.dto.EventRegistrationQuery;
import com.campus.event.module.registration.dto.MyRegistrationQuery;
import com.campus.event.module.registration.dto.RegistrationCreateRequest;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.CancelResultVO;
import com.campus.event.module.registration.vo.CheckinRecordVO;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import com.campus.event.module.registration.vo.MyRegistrationItemVO;
import com.campus.event.module.registration.vo.RegistrationCreatedVO;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.module.registration.vo.TicketVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.RequireRole;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 报名与电子票接口，路径与文档 9.3 的接口清单一一对应。
 *
 * <p>三个约定：
 * <ul>
 *   <li>提交报名必须带 Idempotency-Key（文档 3.5），缺失或超长由 Service 报 10001；</li>
 *   <li>二维码接口返回 image/png 二进制流，是全项目唯一不套统一 JSON 外壳的接口（文档 9.4.5），
 *       异常时仍由 GlobalExceptionHandler 返回统一 JSON；</li>
 *   <li>Controller 只做绑定与包装，状态判断、归属校验全部在 Service。</li>
 * </ul>
 *
 * <p>权限：提交报名限 PARTICIPANT / ORGANIZER（文档 9.3 第 1 条，付费票必须先下单）；
 * 其余读接口只要登录，数据归属在 Service 里按「本人 / 组织者 / ADMIN」判定。
 */
@RestController
@RequestMapping("/api")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping("/registrations")
    @RequireRole({UserRole.PARTICIPANT, UserRole.ORGANIZER})
    public Result<RegistrationCreatedVO> create(
            @RequestHeader(name = BizConstants.IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody RegistrationCreateRequest request) {
        return Result.ok(registrationService.create(request, idempotencyKey), "报名成功");
    }

    @GetMapping("/registrations/my")
    public Result<PageResult<MyRegistrationItemVO>> myTickets(MyRegistrationQuery query) {
        return Result.ok(registrationService.myTickets(query));
    }

    @GetMapping("/registrations/{id}")
    public Result<RegistrationDetailVO> detail(@PathVariable Long id) {
        return Result.ok(registrationService.detail(id));
    }

    @GetMapping("/registrations/{id}/ticket")
    public Result<TicketVO> ticket(@PathVariable Long id) {
        return Result.ok(registrationService.ticket(id));
    }

    /**
     * 二维码 PNG：300×300，内容为 ticketCode。
     * 不缓存（no-store）——票一取消二维码就失效，缓存住会让旧图继续可用。
     */
    @GetMapping(value = "/registrations/{id}/qrcode", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qrcode(@PathVariable Long id) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(registrationService.qrcode(id));
    }

    @PostMapping("/registrations/{id}/cancel")
    public Result<CancelResultVO> cancel(@PathVariable Long id) {
        return Result.ok(registrationService.cancel(id), "已取消报名");
    }

    @GetMapping("/events/{eventId}/registrations")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<PageResult<EventRegistrationItemVO>> eventRegistrations(
            @PathVariable Long eventId, EventRegistrationQuery query) {
        return Result.ok(registrationService.eventRegistrations(eventId, query));
    }

    @GetMapping("/registrations/{id}/checkin-record")
    public Result<List<CheckinRecordVO>> checkinRecords(@PathVariable Long id) {
        return Result.ok(registrationService.checkinRecords(id));
    }
}
