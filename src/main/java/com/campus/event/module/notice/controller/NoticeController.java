package com.campus.event.module.notice.controller;

import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.notice.dto.NoticeQuery;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.notice.vo.NoticeVO;
import com.campus.event.module.notice.vo.UnreadCountVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内通知接口，路径与文档 12.3 的第 1—4 条一一对应。
 *
 * <p>四点约定：
 * <ul>
 *   <li>四个接口都只要求登录，不标 @RequireRole——所有角色都有自己的通知；</li>
 *   <li>接收人一律由 CurrentUser 决定，接口不接收 userId 参数，从入口上杜绝越权读别人的通知；</li>
 *   <li>{@code /api/notices} 不在 TokenInterceptor 的匿名白名单里，未登录由拦截器直接 401；</li>
 *   <li>单个通知的归属判定在 Service 的条件 UPDATE 里完成，Controller 不做状态判断。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    /** 我的通知列表（文档 12.4）：点对点与广播混排，按时间倒序。 */
    @GetMapping
    public Result<PageResult<NoticeVO>> list(NoticeQuery query) {
        return Result.ok(noticeService.myNotices(query));
    }

    /** 未读数量：角标数字，含广播。 */
    @GetMapping("/unread-count")
    public Result<UnreadCountVO> unreadCount() {
        return Result.ok(new UnreadCountVO(noticeService.unreadCount()));
    }

    /** 单条已读：不存在或不属于本人返回 10003。 */
    @PostMapping("/{id}/read")
    public Result<Void> read(@PathVariable Long id) {
        noticeService.markRead(id);
        return Result.ok(null, "已标记为已读");
    }

    /** 全部已读：返回实际更新条数，已经是全部已读时返回 0 而不是报错。 */
    @PostMapping("/read-all")
    public Result<Integer> readAll() {
        return Result.ok(noticeService.markAllRead(), "已全部标记为已读");
    }
}
