package com.campus.event.module.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.event.module.ticket.enums.TicketStatus;
import com.campus.event.module.ticket.enums.TicketTypeKind;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ticket_type 映射，对应 schema.sql 的建表语句。
 *
 * <p>四个注意点（文档 8.6）：
 * <ul>
 *   <li>event_id 与 session_id 都是外键：票种同时挂在真实的活动与场次上，挂错场次就是超卖事故；</li>
 *   <li>available_stock 是全系统库存的唯一真源，只允许通过 Mapper 里那几条带条件的
 *       原子 UPDATE 改动，任何 {@code updateById} 都不得回写这两个 stock 列；</li>
 *   <li>price 用 BigDecimal 存定点数，免费票存 0.00 而不是 NULL，金额计算不判空；</li>
 *   <li>没有 per_user_limit 字段：限购由 registration 的唯一键在数据库层保证（文档 8.6 末段）。</li>
 * </ul>
 */
@Data
@TableName("ticket_type")
public class TicketType {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 冗余的活动 id，与 session_id 双外键，列表按活动聚合时免 JOIN */
    private Long eventId;

    private Long sessionId;

    /** 同一场次内不重名（Service 校验，未建唯一索引） */
    private String name;

    private TicketTypeKind type;

    private BigDecimal price;

    private Integer totalStock;

    /** 库存真源，仅由原子 UPDATE 维护 */
    private Integer availableStock;

    /** 为空表示不限制开售时间 */
    private LocalDateTime saleStart;

    /** 为空表示不限制停售时间 */
    private LocalDateTime saleEnd;

    /** 1 可退 / 0 不可退，退票校验读它 */
    private Integer refundable;

    private TicketStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
