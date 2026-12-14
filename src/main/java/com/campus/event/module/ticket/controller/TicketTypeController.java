package com.campus.event.module.ticket.controller;

import com.campus.event.common.result.Result;
import com.campus.event.module.ticket.dto.TicketStatusRequest;
import com.campus.event.module.ticket.dto.TicketStockAdjustRequest;
import com.campus.event.module.ticket.dto.TicketTypeCreateRequest;
import com.campus.event.module.ticket.dto.TicketTypeUpdateRequest;
import com.campus.event.module.ticket.service.TicketService;
import com.campus.event.module.ticket.vo.StockAdjustedVO;
import com.campus.event.module.ticket.vo.TicketAvailabilityVO;
import com.campus.event.module.ticket.vo.TicketCreatedVO;
import com.campus.event.module.ticket.vo.TicketTypeVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.RequireRole;
import jakarta.validation.Valid;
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
 * 票种接口，路径与文档 8.3 的接口清单一一对应。
 *
 * <p>为什么一个类里挂两组前缀：列表与创建挂在场次下（{@code /api/sessions/{sessionId}/ticket-types}），
 * 详情与维护挂票种下（{@code /api/ticket-types/{id}}），但它们是同一份业务规则，
 * 拆两个类只会让归属判定写两遍。
 *
 * <p>权限：列表与详情是公开读（草稿活动的票种由 Service 折算成 40001 / 30005）；
 * 维护是 ORGANIZER 本人 / ADMIN；余量只要求登录——它是详情页轮询与 M11 工具 checkTicketAvailability
 * 的数据源，不限角色。
 */
@RestController
@RequestMapping("/api")
public class TicketTypeController {

    private final TicketService ticketService;

    public TicketTypeController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping("/sessions/{sessionId}/ticket-types")
    public Result<List<TicketTypeVO>> list(@PathVariable Long sessionId) {
        return Result.ok(ticketService.listBySession(sessionId));
    }

    @GetMapping("/ticket-types/{id}")
    public Result<TicketTypeVO> detail(@PathVariable Long id) {
        return Result.ok(ticketService.detail(id));
    }

    @PostMapping("/sessions/{sessionId}/ticket-types")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<TicketCreatedVO> create(@PathVariable Long sessionId,
                                          @Valid @RequestBody TicketTypeCreateRequest request) {
        return Result.ok(ticketService.create(sessionId, request), "创建成功");
    }

    @PutMapping("/ticket-types/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody TicketTypeUpdateRequest request) {
        ticketService.update(id, request);
        return Result.ok(null, "更新成功");
    }

    @PostMapping("/ticket-types/{id}/stock")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<StockAdjustedVO> adjustStock(@PathVariable Long id,
                                               @Valid @RequestBody TicketStockAdjustRequest request) {
        return Result.ok(ticketService.adjustStock(id, request), "库存调整成功");
    }

    @PatchMapping("/ticket-types/{id}/status")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody TicketStatusRequest request) {
        ticketService.changeStatus(id, request);
        return Result.ok(null, "票种状态已更新");
    }

    @GetMapping("/ticket-types/{id}/availability")
    public Result<TicketAvailabilityVO> availability(@PathVariable Long id) {
        return Result.ok(ticketService.availability(id));
    }
}
