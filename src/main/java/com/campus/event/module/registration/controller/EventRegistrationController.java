package com.campus.event.module.registration.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.registration.dto.EventRegistrationQueryReq;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * M6 第 7 号接口：活动报名名单（文档 9.3 / 9.4.7）。
 * <p>
 * <b>为什么单独一个 Controller</b>：路径是 {@code /api/events/{eventId}/registrations}，
 * 挂在 /api/registrations 下的那个类上就只能靠 {@code @GetMapping("/events/...")} 拼路径，
 * 与「按资源分层」的约定不符。文档 2.4.3 也明确列了两个类
 * （RegistrationController + EventRegistrationController）。
 * <p>
 * 归属校验（组织者本人 / ADMIN）在 Service，Controller 不碰 role 判断。
 */
@Tag(name = "M6 报名与电子票", description = "活动报名名单")
@RestController
@RequestMapping("/api/events/{eventId}/registrations")
@RequiredArgsConstructor
public class EventRegistrationController {

    private final RegistrationService registrationService;
    private final CurrentUser currentUser;

    @Operation(summary = "活动报名名单",
            description = "ORGANIZER 本人 / ADMIN；支持按场次、状态、关键词（单号/票码/姓名）筛选；学号中段脱敏")
    @GetMapping
    public Result<PageResult<EventRegistrationItemVO>> list(@PathVariable("eventId") Long eventId,
                                                            EventRegistrationQueryReq req) {
        Long userId = currentUser.requireUserId();
        return Result.ok(registrationService.eventRegistrations(
                userId, currentUser.roleOrNull(), eventId, req));
    }
}
