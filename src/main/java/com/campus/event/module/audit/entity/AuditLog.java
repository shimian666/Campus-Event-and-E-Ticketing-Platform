package com.campus.event.module.audit.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * audit_log 映射：只写不改不删，查询接口在 M10。
 *
 * <p>没有 updated_at、没有 deleted —— 审计表刻意不参与逻辑删除，
 * 否则「证据」可以被一条 update 抹掉。
 */
@Data
@TableName("audit_log")
public class AuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 操作人 sys_user.id，定时任务写 null */
    private Long operatorId;

    /** 动作标识，取值见 AuditAction */
    private String action;

    /** EVENT / ORDER / TICKET_TYPE / USER 等 */
    private String targetType;

    private Long targetId;

    /** JSON 字符串，记录改前值、改后值、原因，长度上限 1000 */
    private String detail;

    private String ip;

    private LocalDateTime createdAt;
}
