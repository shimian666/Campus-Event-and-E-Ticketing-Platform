package com.campus.event.module.registration.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.registration.dto.CreateRegistrationReq;
import com.campus.event.module.registration.dto.RegistrationQueryReq;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.CancelRegistrationVO;
import com.campus.event.module.registration.vo.RegistrationCreateVO;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.module.registration.vo.RegistrationItemVO;
import com.campus.event.module.registration.vo.TicketCheckinRecordVO;
import com.campus.event.module.registration.vo.TicketVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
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
 * M6 对外接口（文档 9.3 的 8 个）。
 * <p>
 * Controller 只做三件事：取当前用户、调 Service、包 Result。
 * 归属校验、状态判定、分页归一化全在 Service —— 文档 2.4.3 的硬约定。
 * <p>
 * 第 7 号接口（活动报名名单）在 {@link EventRegistrationController}，
 * 因为它的路径前缀是 /api/events/{eventId}，不属于 /api/registrations。
 */
@Tag(name = "M6 报名与电子票", description = "提交报名、票夹、详情、票面、二维码、取消、核验记录")
@RestController
@RequestMapping("/api/registrations")
@RequiredArgsConstructor
public class RegistrationController {

    private final RegistrationService registrationService;
    private final CurrentUser currentUser;

    /**
     * 提交报名（文档 9.4.1）。
     * <p>
     * Idempotency-Key 声明成 required = false 是刻意的：文档要求前端每次点击生成并复用，
     * 但把它做成硬约束会让「curl 手测」和「AI 工具调用」直接 400，而 400 走的不是统一外壳。
     * 不传时降级为 uk_reg_user_active_session 防重，语义仍然安全，只是少了「重复点击返回同一张票」。
     */
    @Operation(summary = "提交报名", description = "免费票 / 实名票；付费票返回 40007 并指向订单接口")
    @PostMapping
    public Result<RegistrationCreateVO> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateRegistrationReq req) {
        Long userId = currentUser.requireUserId();
        return Result.ok(registrationService.create(userId, req, idempotencyKey));
    }

    @Operation(summary = "我的票夹", description = "默认只返回未开场的报名；可按状态与范围筛选，按开场时间排序")
    @GetMapping("/my")
    public Result<PageResult<RegistrationItemVO>> myRegistrations(RegistrationQueryReq req) {
        Long userId = currentUser.requireUserId();
        return Result.ok(registrationService.myRegistrations(userId, req));
    }

    @Operation(summary = "报名详情", description = "本人 / 该活动组织者 / ADMIN 可见；不存在 50002，无权 20003")
    @GetMapping("/{id}")
    public Result<RegistrationDetailVO> detail(@PathVariable("id") Long id) {
        Long userId = currentUser.requireUserId();
        return Result.ok(registrationService.detail(userId, currentUser.roleOrNull(), id));
    }

    @Operation(summary = "电子票票面", description = "姓名脱敏为「姓 + *」；票已取消/退票时 ticketCode 与 qrcodeUrl 为 null")
    @GetMapping("/{id}/ticket")
    public Result<TicketVO> ticket(@PathVariable("id") Long id) {
        Long userId = currentUser.requireUserId();
        return Result.ok(registrationService.ticket(userId, currentUser.roleOrNull(), id));
    }

    /**
     * 二维码图片（文档 9.4.5）：**不套统一 JSON 外壳**，直接返回 image/png。
     * 这是全项目唯一的二进制响应例外，文档要求在这里标注清楚。
     * <p>
     * Cache-Control: no-store —— 票码等同于入场凭证，不允许浏览器/代理缓存。
     * 前端用 &lt;img src&gt; 直接引用时带不上 Authorization 头，M1 的 JWT 落地后
     * 需要改成「先调 ticket 接口拿一次性 qrcodeToken，再用 ?token= 访问」，
     * 这一点已在文档 9.4.5 写明，接口路径本身不变。
     */
    @Operation(summary = "电子票二维码", description = "返回 PNG 二进制流（300×300，纠错级别 M），内容为 ticket_code")
    @GetMapping(value = "/{id}/qrcode", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qrcode(@PathVariable("id") Long id) {
        Long userId = currentUser.requireUserId();
        byte[] png = registrationService.qrCode(userId, currentUser.roleOrNull(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"ticket-" + id + ".png\"")
                .body(png);
    }

    @Operation(summary = "取消报名", description = "回补库存与名额；付费票返回 50004 并带上 orderId 指向退款")
    @PostMapping("/{id}/cancel")
    public Result<CancelRegistrationVO> cancel(@PathVariable("id") Long id) {
        Long userId = currentUser.requireUserId();
        return Result.ok(registrationService.cancel(userId, currentUser.roleOrNull(), id));
    }

    @Operation(summary = "该票的核验记录", description = "本人 / 该活动组织者 / ADMIN；按核验时间倒序")
    @GetMapping("/{id}/checkin-record")
    public Result<List<TicketCheckinRecordVO>> checkinRecords(@PathVariable("id") Long id) {
        Long userId = currentUser.requireUserId();
        return Result.ok(registrationService.checkinRecords(userId, currentUser.roleOrNull(), id));
    }
}
