package com.campus.event.module.event.controller;

import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.event.dto.OrganizerEventQuery;
import com.campus.event.module.event.service.EventService;
import com.campus.event.module.event.vo.EventListItemVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.RequireRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 「我发布的活动」列表（文档 6.3 第 9 条）。
 *
 * <p>单独放在 /api/organizer 下而不是复用 /api/events?organizerId=：
 * 后者需要管理员权限才能按他人 id 查，组织者查自己不该依赖参数校验。
 * 按状态分组的计数走 M10 的 GET /api/organizer/overview，本接口只出列表。
 */
@Tag(name = "M3 我的活动", description = "组织者视角的活动列表（文档第 6 章）")
@RestController
@RequestMapping("/api/organizer")
@RequireRole(UserRole.ORGANIZER)
public class OrganizerEventController {

    private final EventService eventService;

    public OrganizerEventController(EventService eventService) {
        this.eventService = eventService;
    }

    @Operation(summary = "我发布的活动",
            description = "按状态、关键字分页查询当前组织者发布的活动；归属来自 JWT，不接受 organizerId 参数。"
                    + "按状态分组的计数走 M10 的 GET /api/organizer/overview。限 ORGANIZER。")
    @GetMapping("/events")
    public Result<PageResult<EventListItemVO>> myEvents(@ModelAttribute OrganizerEventQuery query) {
        return Result.ok(eventService.myEvents(query));
    }
}
