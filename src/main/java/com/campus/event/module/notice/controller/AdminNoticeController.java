package com.campus.event.module.notice.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.result.Result;
import com.campus.event.module.notice.dto.BroadcastNoticeReq;
import com.campus.event.module.notice.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理员广播通知（文档 12.3 第 5 号接口）。
 * <p>
 * 单独一个 Controller 的原因：路径前缀是 /api/admin/**，与参与者侧的 /api/notices 权限模型不同，
 * 混在一个类里迟早会把 @PreAuthorize 加错位置。
 */
@Tag(name = "M9 站内通知 · 管理端", description = "广播通知")
@RestController
@RequestMapping("/api/admin/notices")
@RequiredArgsConstructor
public class AdminNoticeController {

    private final NoticeService noticeService;
    private final CurrentUser currentUser;

    @Operation(summary = "发布广播通知", description = "仅 ADMIN；插入一条 user_id 为 NULL 的通知，所有用户可见")
    @PostMapping("/broadcast")
    public Result<Map<String, Long>> broadcast(@Valid @RequestBody BroadcastNoticeReq req) {
        currentUser.requireAdmin();
        Long noticeId = noticeService.broadcast(req);
        return Result.ok(Map.of("id", noticeId));
    }
}
