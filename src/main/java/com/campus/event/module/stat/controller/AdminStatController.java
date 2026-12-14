package com.campus.event.module.stat.controller;

import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.audit.dto.AuditLogQuery;
import com.campus.event.module.audit.service.AuditQueryService;
import com.campus.event.module.audit.vo.AuditLogVO;
import com.campus.event.module.stat.service.StatService;
import com.campus.event.module.stat.vo.AdminOverviewVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.RequireRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台运营接口，路径与文档附录 A 的 70—71 条对应，均限 ADMIN。
 */
@Tag(name = "M10 平台运营", description = "平台运营概览与审计日志（文档第 13 章）")
@RestController
@RequestMapping("/api/admin")
@RequireRole(UserRole.ADMIN)
public class AdminStatController {

    private final StatService statService;
    private final AuditQueryService auditQueryService;

    public AdminStatController(StatService statService, AuditQueryService auditQueryService) {
        this.statService = statService;
        this.auditQueryService = auditQueryService;
    }

    @Operation(summary = "平台概览（ADMIN）",
            description = "返回用户数、活动数、报名数与支付总额四项平台级聚合，供运营首屏使用。限 ADMIN。")
    @GetMapping("/overview")
    public Result<AdminOverviewVO> overview() {
        return Result.ok(statService.adminOverview());
    }

    @Operation(summary = "审计日志查询（ADMIN）",
            description = "按动作、操作人、目标与时间范围分页查询 audit_log，按时间倒序。限 ADMIN。")
    @GetMapping("/audit-logs")
    public Result<PageResult<AuditLogVO>> auditLogs(@ModelAttribute AuditLogQuery query) {
        return Result.ok(auditQueryService.page(query));
    }
}
