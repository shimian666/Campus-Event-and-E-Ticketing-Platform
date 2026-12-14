package com.campus.event.module.audit.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 审计日志查询条件（文档 13.4.3）。
 *
 * <p>时间参数按项目统一的 {@code yyyy-MM-dd HH:mm:ss} 绑定，与 JacksonConfig 的出参格式一致，
 * 前端把同一串值来回传即可。
 */
@Data
public class AuditLogQuery {

    private String action;

    private Long operatorId;

    private String targetType;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    private int page = 1;

    private int size = 10;
}
