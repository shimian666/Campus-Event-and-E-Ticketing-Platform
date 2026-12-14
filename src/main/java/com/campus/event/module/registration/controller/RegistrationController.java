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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "M6 报名与电子票", description = "免费票报名、票夹、电子票、二维码、取消与名单（文档第 9 章）")
@RestController
@RequestMapping("/api")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @Operation(summary = "提交报名（幂等）",
            description = "必须带 Idempotency-Key（缺失或超长返回 10001）。一次事务内：校验活动/场次/票种状态、"
                    + "原子扣减 ticket_type.available_stock 与 event_session.booked、写 registration、写 REGISTER_SUCCESS 通知。"
                    + "同一用户同一场次重复报名由 uk_reg_user_active_session 挡下（50001）。付费票必须先走 M7 下单。"
                    + "限 PARTICIPANT / ORGANIZER。")
    @PostMapping("/registrations")
    @RequireRole({UserRole.PARTICIPANT, UserRole.ORGANIZER})
    public Result<RegistrationCreatedVO> create(
            @RequestHeader(name = BizConstants.IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody RegistrationCreateRequest request) {
        return Result.ok(registrationService.create(request, idempotencyKey), "报名成功");
    }

    @Operation(summary = "我的票夹",
            description = "按状态（REGISTERED / CHECKED_IN / CANCELLED / REFUNDED）分页查询本人报名，"
                    + "服务端计算 canCancel 与 canCheckIn 后下发，前端不要自行按状态推导。只要求登录。")
    @GetMapping("/registrations/my")
    public Result<PageResult<MyRegistrationItemVO>> myTickets(MyRegistrationQuery query) {
        return Result.ok(registrationService.myTickets(query));
    }

    @Operation(summary = "报名详情",
            description = "返回报名、电子票、场次票种与签到记录；本人、活动组织者与 ADMIN 可读，其余 403。只要求登录。")
    @GetMapping("/registrations/{id}")
    public Result<RegistrationDetailVO> detail(@PathVariable Long id) {
        return Result.ok(registrationService.detail(id));
    }

    @Operation(summary = "电子票信息",
            description = "返回票码、场次时间、座位/票种与入场须知，供票夹详情页渲染。只要求登录，归属在 Service 校验。")
    @GetMapping("/registrations/{id}/ticket")
    public Result<TicketVO> ticket(@PathVariable Long id) {
        return Result.ok(registrationService.ticket(id));
    }

    /**
     * 二维码 PNG：300×300，内容为 ticketCode。
     * 不缓存（no-store）——票一取消二维码就失效，缓存住会让旧图继续可用。
     */
    @Operation(summary = "二维码 PNG",
            description = "返回 image/png 二进制流（300×300，内容为 ticketCode），不套统一 JSON 外壳；"
                    + "Cache-Control: no-store，票一取消二维码立即失效。异常时仍返回统一 JSON。只要求登录。")
    @GetMapping(value = "/registrations/{id}/qrcode", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qrcode(@PathVariable Long id) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(registrationService.qrcode(id));
    }

    @Operation(summary = "取消报名",
            description = "事务内：报名置 CANCELLED、回补票种库存与场次 booked、写 EVENT_CHANGED 通知。"
                    + "已签到、场次已开始或付费票未退款时不可取消（50003）。只要求登录，归属在 Service 校验。")
    @PostMapping("/registrations/{id}/cancel")
    public Result<CancelResultVO> cancel(@PathVariable Long id) {
        return Result.ok(registrationService.cancel(id), "已取消报名");
    }

    @Operation(summary = "活动报名名单",
            description = "按场次、状态、关键字分页查询某活动的报名名单，含签到时间。限活动组织者本人 / ADMIN。")
    @GetMapping("/events/{eventId}/registrations")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<PageResult<EventRegistrationItemVO>> eventRegistrations(
            @PathVariable Long eventId, EventRegistrationQuery query) {
        return Result.ok(registrationService.eventRegistrations(eventId, query));
    }

    @Operation(summary = "该票核验记录",
            description = "返回这张电子票的 check_in_record 列表（成功、重复、无效等），供票夹详情展示入场时间。只要求登录。")
    @GetMapping("/registrations/{id}/checkin-record")
    public Result<List<CheckinRecordVO>> checkinRecords(@PathVariable Long id) {
        return Result.ok(registrationService.checkinRecords(id));
    }
}
