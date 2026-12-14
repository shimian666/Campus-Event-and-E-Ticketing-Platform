package com.campus.event.module.session.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 场次余量里的单个票种（文档 7.2「场次余量查询」的「各票种余量」）。
 *
 * <p>只读投影，字段对齐 ticket_type 表；M5 落地后票种的写操作仍在 M5，
 * 本类只服务「组织者看这一场还剩多少票」这一个场景。
 *
 * <p>status 与 availableStock 同时返回：真正的余量看 availableStock，
 * status=SOLD_OUT / OFFLINE 只用于展示与解释「为什么点不进去」（文档 8.1）。
 */
@Data
public class TicketStockVO {

    private Long id;

    private String name;

    /** FREE / PAID / REALNAME 原样透出 */
    private String type;

    private BigDecimal price;

    private Integer totalStock;

    private Integer availableStock;

    private LocalDateTime saleStart;

    private LocalDateTime saleEnd;

    private Integer refundable;

    private String status;
}
