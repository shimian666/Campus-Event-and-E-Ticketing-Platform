package com.campus.event.module.registration.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报名记录实体，对应 registration 表（sql/schema.sql，文档 9.8）。
 * <p>
 * 三个必须知道的列级约束：
 * <ol>
 *   <li>{@code quantity} 被 {@code ck_reg_quantity_one} 钉死为 1——一条报名 = 一张票 = 一个码；</li>
 *   <li>{@code active_session} 是 STORED 生成列：有效报名时取 session_id，取消后变 NULL；
 *       配合 {@code uk_reg_user_active_session (user_id, active_session)} 实现
 *       「并发重复报名被挡住」+「取消后可重新报名」（MySQL 唯一索引允许多个 NULL）；</li>
 *   <li>{@code idempotency_key} 可空，唯一键 {@code uk_reg_idempotency} 只在非 NULL 时生效。</li>
 * </ol>
 * 生成列与幂等键都不参与 INSERT：前者由数据库算，后者由 Service 按需赋值。
 */
@Data
@TableName("registration")
public class Registration {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 对外单号：R + yyyyMMdd + 6 位日内序号（uk_reg_no） */
    private String registrationNo;

    /** 电子票码：EVT + 12 位 Base32，二维码内容就是它（uk_reg_ticket_code） */
    private String ticketCode;

    private Long userId;

    private Long eventId;

    private Long sessionId;

    /** 票种 id，列名是 ticket_id（对应 ticket_type.id） */
    private Long ticketId;

    /** 固定为 1，ck_reg_quantity_one 兜底 */
    private Integer quantity;

    /** 实付金额；免费票为 0.00，不允许 NULL */
    private BigDecimal amount;

    /** REGISTERED / CHECKED_IN / CANCELLED / REFUNDED */
    private String status;

    /** 幂等键：前端每次点击生成 UUID，重试复用同一个值 */
    private String idempotencyKey;

    /** 未签到时为 NULL，不填 1970 这类假时间 */
    private LocalDateTime checkInTime;

    private LocalDateTime cancelledAt;

    /** 乐观锁，防「签到」与「取消」并发覆盖 */
    private Integer version;

    /**
     * STORED 生成列，由数据库计算，**绝不能参与写**：
     * 一旦出现在 INSERT/UPDATE 里，MySQL 会直接报 "The value specified for generated column ... is not allowed"。
     */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Long activeSession;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
