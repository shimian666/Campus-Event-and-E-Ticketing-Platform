package com.campus.event.module.event.controller;

import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.event.dto.EventCreateRequest;
import com.campus.event.module.event.dto.EventQuery;
import com.campus.event.module.event.dto.EventUpdateRequest;
import com.campus.event.module.event.service.EventService;
import com.campus.event.module.event.vo.EventCreatedVO;
import com.campus.event.module.event.vo.EventDetailVO;
import com.campus.event.module.event.vo.EventListItemVO;
import com.campus.event.module.event.vo.EventSuggestVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.RequireRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 活动接口，路径与文档 6.3 的接口清单一一对应。
 *
 * <p>列表、详情、联想是公开读（TokenInterceptor 的 OPEN_READ_PREFIXES 已放行，
 * 带令牌会注入身份用于「我的报名」与草稿可见性）；其余接口限组织者与管理员，
 * 「是不是本人活动」的判定在 Service 里做。
 */
@Tag(name = "M3 活动", description = "活动列表、详情、草稿创建、编辑、发布、取消、结束与删除（文档第 6 章）")
@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @Operation(summary = "活动分页列表（公开）",
            description = "按分类、状态、关键字与时间范围分页查询；列表不返回 description/notice 长文本，"
                    + "并聚合场次数、最低票价与剩余总量。匿名可读。")
    @GetMapping
    public Result<PageResult<EventListItemVO>> page(@ModelAttribute EventQuery query) {
        return Result.ok(eventService.page(query));
    }

    @Operation(summary = "活动标题联想",
            description = "按标题前缀返回候选，供搜索框下拉提示；keyword 为空时返回最近发布的活动标题。匿名可读。")
    @GetMapping("/suggest")
    public Result<List<EventSuggestVO>> suggest(@RequestParam(required = false) String keyword) {
        return Result.ok(eventService.suggest(keyword));
    }

    @Operation(summary = "活动详情（公开）",
            description = "返回主表、组织者摘要、场次与票种实时余量；带令牌且本人有有效报名时附 myRegistration。"
                    + "未发布活动对非归属者返回 30002。匿名可读。")
    @GetMapping("/{id}")
    public Result<EventDetailVO> detail(@PathVariable Long id) {
        return Result.ok(eventService.detail(id));
    }

    @Operation(summary = "创建活动（草稿）",
            description = "只落 event_info 主记录，状态固定 DRAFT；organizerId 取自 JWT，不接受前端传入。"
                    + "场次与票种在 M4、M5 单独创建。限 ORGANIZER / ADMIN。")
    @PostMapping
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<EventCreatedVO> create(@Valid @RequestBody EventCreateRequest request) {
        return Result.ok(eventService.create(request), "创建成功");
    }

    @Operation(summary = "编辑活动",
            description = "按当前状态计算允许修改的字段集合；草稿可改全部，已发布只允许时间与文案类字段。"
                    + "请求体包含不允许的字段且值发生变化时返回 30002 并指明字段名，不静默忽略。")
    @PutMapping("/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody EventUpdateRequest request) {
        eventService.update(id, request);
        return Result.ok(null, "更新成功");
    }

    @Operation(summary = "发布活动",
            description = "DRAFT → PUBLISHED。要求至少一个场次和一个票种，否则拒绝；发布后票种随场次对外可见，"
                    + "并写入 EVENT_PUBLISH 审计。")
    @PostMapping("/{id}/publish")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> publish(@PathVariable Long id) {
        eventService.publish(id);
        return Result.ok(null, "发布成功");
    }

    @Operation(summary = "取消活动（级联）",
            description = "PUBLISHED → CANCELLED，级联关闭场次，并给已报名用户写 EVENT_CHANGED 通知；"
                    + "写 EVENT_CANCEL 审计。已结束或已取消的活动再次取消返回状态错误。")
    @PostMapping("/{id}/cancel")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> cancel(@PathVariable Long id) {
        eventService.cancel(id);
        return Result.ok(null, "活动已取消");
    }

    @Operation(summary = "结束活动",
            description = "PUBLISHED → FINISHED。结束后不再接受新报名，已有报名仍可核验入场（场次时间窗内）。")
    @PostMapping("/{id}/finish")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> finish(@PathVariable Long id) {
        eventService.finish(id);
        return Result.ok(null, "活动已结束");
    }

    @Operation(summary = "删除草稿活动",
            description = "仅 DRAFT 可删除，逻辑删除（deleted=1）；已发布活动请走取消。已有场次或票种时拒绝删除。")
    @DeleteMapping("/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> delete(@PathVariable Long id) {
        eventService.delete(id);
        return Result.ok(null, "删除成功");
    }
}
