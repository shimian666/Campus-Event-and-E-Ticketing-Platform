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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "M4 场次", description = "场次创建、维护、状态与实时余量（文档第 7 章）")
@RestController
@RequestMapping("/api")
public class SessionController {

    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Operation(summary = "场次列表", description = "按活动查询场次，含容量、已报名数与状态；未发布活动对非归属者返回 30002。匿名可读。")
    @GetMapping("/events/{eventId}/sessions")
    public Result<List<SessionVO>> list(@PathVariable Long eventId) {
        return Result.ok(sessionService.listByEvent(eventId));
    }

    @Operation(summary = "场次详情", description = "按 id 查询场次，含场地、时间窗与票种余量汇总。匿名可读。")
    @GetMapping("/sessions/{id}")
    public Result<SessionVO> detail(@PathVariable Long id) {
        return Result.ok(sessionService.detail(id));
    }

    @Operation(summary = "创建场次",
            description = "校验活动归属与场地时间冲突（idx_session_venue_time），冲突返回 30006；"
                    + "capacity 与票种库存的总额在 M5 校验。限 ORGANIZER 本人 / ADMIN。")
    @PostMapping("/events/{eventId}/sessions")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<SessionCreatedVO> create(@PathVariable Long eventId,
                                           @Valid @RequestBody SessionCreateRequest request) {
        SessionCreatedVO created = sessionService.create(eventId, request);
        String message = created.visible() ? "创建成功，该场次已对用户可见" : "创建成功";
        return Result.ok(created, message);
    }

    @Operation(summary = "修改场次",
            description = "时间或场地变更会重跑冲突检测；缩小容量不得小于已报名数（ck_session_booked 兜底）。"
                    + "clearVenue=true 表示清空场地。限 ORGANIZER 本人 / ADMIN。")
    @PutMapping("/sessions/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SessionUpdateRequest request) {
        sessionService.update(id, request);
        return Result.ok(null, "更新成功");
    }

    @Operation(summary = "删除场次", description = "逻辑删除；已有有效报名或订单的场次不允许删除。限 ORGANIZER 本人 / ADMIN。")
    @DeleteMapping("/sessions/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> delete(@PathVariable Long id) {
        sessionService.delete(id);
        return Result.ok(null, "删除成功");
    }

    @Operation(summary = "开放 / 关闭场次",
            description = "OPEN 与 CLOSED 之间切换，取值为 {status: \"OPEN\"|\"CLOSED\"}。关闭只影响新报名，"
                    + "已报名用户仍可签到入场；场次结束后置 FINISHED。限 ORGANIZER 本人 / ADMIN。")
    @PatchMapping("/sessions/{id}/status")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> changeStatus(@PathVariable Long id,
                                     @Valid @RequestBody SessionStatusRequest request) {
        sessionService.changeStatus(id, request);
        return Result.ok(null, "场次状态已更新");
    }

    @Operation(summary = "场次实时余量",
            description = "按票种返回 availableStock 与可售判断，是详情页轮询与智能体 checkTicketAvailability 的数据源。"
                    + "只要求登录，不限角色。")
    @GetMapping("/sessions/{id}/availability")
    public Result<SessionAvailabilityVO> availability(@PathVariable Long id) {
        return Result.ok(sessionService.availability(id));
    }
}
