package com.campus.event.module.notice.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.notice.dto.NoticeQueryReq;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.notice.vo.NoticeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 我的通知（文档 12.3 第 1—4 号接口）。
 * <p>
 * Controller 只做三件事：取当前用户、调 Service、包 Result。
 * 状态判断、归属校验、分页归一化一律在 Service 里——这是文档 2.4.3 的硬约定。
 */
@Tag(name = "M9 站内通知", description = "我的通知、未读数、已读标记")
@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;
    private final CurrentUser currentUser;

    @Operation(summary = "我的通知列表", description = "含点对点与广播，按时间倒序分页；可按类型与已读状态筛选")
    @GetMapping
    public Result<PageResult<NoticeVO>> myNotices(NoticeQueryReq req) {
        Long userId = currentUser.requireUserId();
        return Result.ok(noticeService.myNotices(userId, req));
    }

    @Operation(summary = "未读数量", description = "角标数字；含广播通知")
    @GetMapping("/unread-count")
    public Result<Map<String, Integer>> unreadCount() {
        Long userId = currentUser.requireUserId();
        return Result.ok(Map.of("unread", noticeService.unreadCount(userId)));
    }

    @Operation(summary = "标记单条已读", description = "只能操作本人通知或广播；不存在/无权时返回 10003")
    @PostMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable("id") Long id) {
        Long userId = currentUser.requireUserId();
        noticeService.markRead(userId, id);
        return Result.ok();
    }

    @Operation(summary = "全部标记已读", description = "返回本次改变的条数")
    @PostMapping("/read-all")
    public Result<Map<String, Integer>> markAllRead() {
        Long userId = currentUser.requireUserId();
        return Result.ok(Map.of("changed", noticeService.markAllRead(userId)));
    }
}
