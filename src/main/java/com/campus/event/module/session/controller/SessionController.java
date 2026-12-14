package com.campus.event.module.session.controller;

import com.campus.event.common.result.Result;
import com.campus.event.module.session.dto.SessionCreateRequest;
import com.campus.event.module.session.dto.SessionStatusRequest;
import com.campus.event.module.session.dto.SessionUpdateRequest;
import com.campus.event.module.session.service.SessionService;
import com.campus.event.module.session.vo.SessionAvailabilityVO;
import com.campus.event.module.session.vo.SessionCreatedVO;
import com.campus.event.module.session.vo.SessionVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.RequireRole;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 场次接口，路径与文档 7.3 的接口清单一一对应。
 *
 * <p>为什么一个类里挂两组路径：文档把它们放在两个前缀下——
 * 列表与创建挂在活动下（{@code /api/events/{eventId}/sessions}），
 * 详情与维护挂在场次下（{@code /api/sessions/{id}}），
 * 但它们是同一个模块的同一份业务规则，拆成两个 Controller 只会让 {@code requireManageable}
 * 之类的判定写两遍。这里用类级 {@code /api} + 方法级完整路径表达。
 *
 * <p>权限：列表、详情是公开读（未发布活动由 Service 折算成 30005）；
 * 维护是 ORGANIZER 本人 / ADMIN；余量只要求登录——它是详情页与 M11 智能体工具的数据来源，
 * 不限制角色（文档 7.3 第 7 条）。
 */
@RestController
@RequestMapping("/api")
public class SessionController {

    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @GetMapping("/events/{eventId}/sessions")
    public Result<List<SessionVO>> list(@PathVariable Long eventId) {
        return Result.ok(sessionService.listByEvent(eventId));
    }

    @GetMapping("/sessions/{id}")
    public Result<SessionVO> detail(@PathVariable Long id) {
        return Result.ok(sessionService.detail(id));
    }

    @PostMapping("/events/{eventId}/sessions")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<SessionCreatedVO> create(@PathVariable Long eventId,
                                           @Valid @RequestBody SessionCreateRequest request) {
        SessionCreatedVO created = sessionService.create(eventId, request);
        String message = created.visible() ? "创建成功，该场次已对用户可见" : "创建成功";
        return Result.ok(created, message);
    }

    @PutMapping("/sessions/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SessionUpdateRequest request) {
        sessionService.update(id, request);
        return Result.ok(null, "更新成功");
    }

    @DeleteMapping("/sessions/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> delete(@PathVariable Long id) {
        sessionService.delete(id);
        return Result.ok(null, "删除成功");
    }

    @PatchMapping("/sessions/{id}/status")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> changeStatus(@PathVariable Long id,
                                     @Valid @RequestBody SessionStatusRequest request) {
        sessionService.changeStatus(id, request);
        return Result.ok(null, "场次状态已更新");
    }

    @GetMapping("/sessions/{id}/availability")
    public Result<SessionAvailabilityVO> availability(@PathVariable Long id) {
        return Result.ok(sessionService.availability(id));
    }
}
