package com.campus.event.module.audit.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审计日志查询出参（文档 13.4.3）。
 *
 * <p>只出不改：接口不提供任何写操作，detail 原样返回 JSON 字符串（改前值/改后值/原因）。
 */
@Data
public class AuditLogVO {

    private Long id;

    private Long operatorId;

    private String action;

    private String targetType;

    private Long targetId;

    private String detail;

    private String ip;

    private LocalDateTime createdAt;
}
