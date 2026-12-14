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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台运营接口，路径与文档附录 A 的 70—71 条对应，均限 ADMIN。
 */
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

    @GetMapping("/overview")
    public Result<AdminOverviewVO> overview() {
        return Result.ok(statService.adminOverview());
    }

    @GetMapping("/audit-logs")
    public Result<PageResult<AuditLogVO>> auditLogs(@ModelAttribute AuditLogQuery query) {
        return Result.ok(auditQueryService.page(query));
    }
}
