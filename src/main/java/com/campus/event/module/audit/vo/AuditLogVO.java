package com.campus.event.module.audit.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审计日志查询出参（文档 13.4.3）。
 *
 * <p>只出不改：接口不提供任何写操作，detail 原样返回 JSON 字符串（改前值/改后值/原因）。
 */
@Schema(description = "审计日志查询出参，只读")
@Data
public class AuditLogVO {

    @Schema(description = "审计日志 ID", example = "1")
    private Long id;

    @Schema(description = "操作人用户 ID", example = "1")
    private Long operatorId;

    @Schema(description = "动作标识，取值见 AuditAction", example = "EVENT_PUBLISH")
    private String action;

    @Schema(description = "目标类型，如 EVENT / ORDER / TICKET_TYPE / USER", example = "EVENT")
    private String targetType;

    @Schema(description = "目标对象 ID", example = "1")
    private Long targetId;

    @Schema(description = "变更详情 JSON 字符串，含改前值、改后值与原因")
    private String detail;

    @Schema(description = "操作人 IP", example = "127.0.0.1")
    private String ip;

    @Schema(description = "日志创建时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;
}
