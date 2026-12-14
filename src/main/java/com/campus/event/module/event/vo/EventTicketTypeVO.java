package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 活动详情里挂在场次下的票种余量摘要（文档 6.4.2 的 ticketTypes 元素）。
 *
 * <p>只读投影，字段对齐 ticket_type 表；真正的库存扣减在 M5，本模块不写这张表。
 */
@Data
@Schema(description = "活动详情中的票种余量摘要")
public class EventTicketTypeVO {

    /** 所属场次，Service 按它把票种分到 sessions 里 */
    @Schema(description = "所属场次 ID，Service 按它把票种分到 sessions 里", example = "1")
    private Long sessionId;

    @Schema(description = "票种 ID", example = "1")
    private Long id;

    @Schema(description = "票种名称", example = "学生票")
    private String name;

    /** FREE / PAID / REALNAME 原样透出 */
    @Schema(description = "票种类型，取值 FREE / PAID / REALNAME", example = "PAID")
    private String type;

    @Schema(description = "票价", example = "120.00")
    private BigDecimal price;

    @Schema(description = "当前可售余量", example = "100")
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
