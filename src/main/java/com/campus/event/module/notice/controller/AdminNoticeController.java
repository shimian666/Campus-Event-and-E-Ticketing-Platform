package com.campus.event.module.notice.controller;

import com.campus.event.common.result.Result;
import com.campus.event.module.notice.dto.BroadcastRequest;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.RequireRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员广播接口，对应文档 12.3 第 5 条。
 *
 * <p>路径挂在 /api/admin 下，但控制器留在 notice 模块：
 * M10 的 AdminStatController 只做只读聚合，广播是 M9 的写能力，
 * 放进统计控制器会让「M10 不产生业务数据」这条边界失效。
 * 类级 @RequireRole(ADMIN) 与 M10 的写法一致，两层路径前缀不冲突。
 */
@Tag(name = "M9 通知广播", description = "管理员广播（文档第 12 章）")
@RestController
@RequestMapping("/api/admin/notices")
@RequireRole(UserRole.ADMIN)
public class AdminNoticeController {

    private final NoticeService noticeService;

    public AdminNoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    /**
     * 广播给全部用户：只写一行 user_id 为 NULL 的通知，不按用户展开。
     *
     * @return 新建通知的 id
     */
    @Operation(summary = "发布广播（ADMIN）",
            description = "只写一行 user_id 为 NULL 的通知，不按用户展开，所有用户的未读数与列表都能读到；返回新通知 id。限 ADMIN。")
    @PostMapping("/broadcast")
    public Result<Long> broadcast(@Valid @RequestBody BroadcastRequest request) {
        return Result.ok(noticeService.broadcast(request), "广播已发布");
    }
}
