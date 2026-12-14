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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "M5 票种与库存", description = "票种配置、上下架、库存调整与实时余量（文档第 8 章）")
@RestController
@RequestMapping("/api")
public class TicketTypeController {

    private final TicketService ticketService;

    public TicketTypeController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @Operation(summary = "票种列表", description = "按场次查询票种，含价格、总库存、剩余库存与在售状态。匿名可读。")
    @GetMapping("/sessions/{sessionId}/ticket-types")
    public Result<List<TicketTypeVO>> list(@PathVariable Long sessionId) {
        return Result.ok(ticketService.listBySession(sessionId));
    }

    @Operation(summary = "票种详情", description = "按 id 查询票种；不存在返回 40001，草稿活动对非归属者返回 30002。匿名可读。")
    @GetMapping("/ticket-types/{id}")
    public Result<TicketTypeVO> detail(@PathVariable Long id) {
        return Result.ok(ticketService.detail(id));
    }

    @Operation(summary = "创建票种",
            description = "票种挂在场次上；免费票 price 必须为 0，付费票 price 大于 0；total_stock 不得超过场次剩余名额。"
                    + "限 ORGANIZER 本人 / ADMIN。")
    @PostMapping("/sessions/{sessionId}/ticket-types")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<TicketCreatedVO> create(@PathVariable Long sessionId,
                                          @Valid @RequestBody TicketTypeCreateRequest request) {
        return Result.ok(ticketService.create(sessionId, request), "创建成功");
    }

    @Operation(summary = "修改票种",
            description = "改名称、价格、开售/停售时间与可退标记；已售出的库存不能通过本接口回退，走库存调整。"
                    + "限 ORGANIZER 本人 / ADMIN。")
    @PutMapping("/ticket-types/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody TicketTypeUpdateRequest request) {
        ticketService.update(id, request);
        return Result.ok(null, "更新成功");
    }

    @Operation(summary = "调整库存（留审计）",
            description = "按增量调整 total_stock 与 available_stock，调整后不得低于已售出数量；"
                    + "写 TICKET_STOCK_ADJUST 审计。限 ORGANIZER 本人 / ADMIN。")
    @PostMapping("/ticket-types/{id}/stock")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<StockAdjustedVO> adjustStock(@PathVariable Long id,
                                               @Valid @RequestBody TicketStockAdjustRequest request) {
        return Result.ok(ticketService.adjustStock(id, request), "库存调整成功");
    }

    @Operation(summary = "上架 / 下架",
            description = "ON_SALE 与 OFFLINE 之间切换，取值为 {status: \"ON_SALE\"|\"OFFLINE\"}；"
                    + "售罄由库存归零自动置 SOLD_OUT。限 ORGANIZER 本人 / ADMIN。")
    @PatchMapping("/ticket-types/{id}/status")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody TicketStatusRequest request) {
        ticketService.changeStatus(id, request);
        return Result.ok(null, "票种状态已更新");
    }

    @Operation(summary = "实时余量与可售判断",
            description = "返回 availableStock、是否在售、是否在开售时间窗内与 canBuy 结论；只要求登录，不限角色。")
    @GetMapping("/ticket-types/{id}/availability")
    public Result<TicketAvailabilityVO> availability(@PathVariable Long id) {
        return Result.ok(ticketService.availability(id));
    }
}
