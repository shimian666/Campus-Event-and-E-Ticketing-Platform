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
@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public Result<PageResult<EventListItemVO>> page(@ModelAttribute EventQuery query) {
        return Result.ok(eventService.page(query));
    }

    @GetMapping("/suggest")
    public Result<List<EventSuggestVO>> suggest(@RequestParam(required = false) String keyword) {
        return Result.ok(eventService.suggest(keyword));
    }

    @GetMapping("/{id}")
    public Result<EventDetailVO> detail(@PathVariable Long id) {
        return Result.ok(eventService.detail(id));
    }

    @PostMapping
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<EventCreatedVO> create(@Valid @RequestBody EventCreateRequest request) {
        return Result.ok(eventService.create(request), "创建成功");
    }

    @PutMapping("/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody EventUpdateRequest request) {
        eventService.update(id, request);
        return Result.ok(null, "更新成功");
    }

    @PostMapping("/{id}/publish")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> publish(@PathVariable Long id) {
        eventService.publish(id);
        return Result.ok(null, "发布成功");
    }

    @PostMapping("/{id}/cancel")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> cancel(@PathVariable Long id) {
        eventService.cancel(id);
        return Result.ok(null, "活动已取消");
    }

    @PostMapping("/{id}/finish")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> finish(@PathVariable Long id) {
        eventService.finish(id);
        return Result.ok(null, "活动已结束");
    }

    @DeleteMapping("/{id}")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<Void> delete(@PathVariable Long id) {
        eventService.delete(id);
        return Result.ok(null, "删除成功");
    }
}
