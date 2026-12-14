package com.campus.event.module.audit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 审计日志查询条件（文档 13.4.3）。
 *
 * <p>时间参数按项目统一的 {@code yyyy-MM-dd HH:mm:ss} 绑定，与 JacksonConfig 的出参格式一致，
 * 前端把同一串值来回传即可。
 */
@Schema(description = "审计日志查询条件，时间按 yyyy-MM-dd HH:mm:ss 绑定")
@Data
public class AuditLogQuery {

    @Schema(description = "动作标识，取值见 AuditAction，可空", example = "EVENT_PUBLISH")
    private String action;

    @Schema(description = "操作人用户 ID，可空", example = "1")
    private Long operatorId;

    @Schema(description = "目标类型，如 EVENT / ORDER / TICKET_TYPE / USER，可空", example = "EVENT")
    private String targetType;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "起始时间，含边界", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "结束时间，含边界", example = "2026-12-20 19:00:00")
    private LocalDateTime endTime;

    @Schema(description = "页码，小于 1 时按 1 处理", example = "1")
    private int page = 1;

    @Schema(description = "每页条数，上限 100", example = "10")
    private int size = 10;
}
