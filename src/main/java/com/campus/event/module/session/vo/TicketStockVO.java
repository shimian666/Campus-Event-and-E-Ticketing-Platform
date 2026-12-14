package com.campus.event.module.session.vo;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "场次余量中的单个票种")
public class TicketStockVO {

    @Schema(description = "票种 ID", example = "1")
    private Long id;

    @Schema(description = "票种名称", example = "学生票")
    private String name;

    /** FREE / PAID / REALNAME 原样透出 */
    @Schema(description = "票种类型，取值 FREE / PAID / REALNAME", example = "PAID")
    private String type;

    @Schema(description = "票价", example = "120.00")
    private BigDecimal price;

    @Schema(description = "库存总量", example = "100")
    private Integer totalStock;

    @Schema(description = "当前可售余量，判断是否有票以此为准", example = "100")
    private Integer availableStock;

    @Schema(description = "开售时间，为空表示不限", example = "2026-12-01 00:00:00")
    private LocalDateTime saleStart;

    @Schema(description = "停售时间，为空表示不限", example = "2026-12-20 18:00:00")
    private LocalDateTime saleEnd;

    @Schema(description = "是否可退，1 表示可退、0 表示不可退", example = "1")
    private Integer refundable;

    @Schema(description = "票种状态，取值 ON_SALE / SOLD_OUT / OFFLINE", example = "ON_SALE")
    private String status;
}
