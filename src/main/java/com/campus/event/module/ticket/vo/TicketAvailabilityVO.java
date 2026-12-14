package com.campus.event.module.ticket.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 实时余量出参（文档 8.4.4 的 GET /api/ticket-types/{id}/availability）。
 *
 * <p>onSale 是四个条件的合取：status 不是 OFFLINE、不在下架态、在售卖窗口内、available_stock &gt; 0。
 * reason 在 onSale 为 false 时说明是哪一条不满足，前端直接展示，不再自己拼文案。
 *
 * <p>本接口是 M11 工具 checkTicketAvailability 的唯一数据源，也是详情页轮询的目标；
 * 只读不加锁，允许返回略陈旧的数字，最终以报名接口的扣减为准（文档 8.4.4）。
 */
@Data
@Schema(description = "票种实时余量")
public class TicketAvailabilityVO {

    @Schema(description = "票种 ID", example = "1")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "学生票")
    private String name;

    @Schema(description = "票价", example = "120.00")
    private BigDecimal price;

    @Schema(description = "当前可售余量", example = "100")
    private Integer availableStock;

    @Schema(description = "库存总量", example = "100")
    private Integer totalStock;

    /** 当前是否可以下单 / 报名 */
    @Schema(description = "当前是否可以下单或报名", example = "true")
    private boolean onSale;

    /** onSale 为 false 时的原因：已售罄 / 未开售 / 已停售 / 已下架 */
    @Schema(description = "不可售原因：已售罄 / 未开售 / 已停售 / 已下架，可售时为 null", example = "已售罄")
    private String reason;

    @Schema(description = "开售时间，为空表示不限", example = "2026-12-01 00:00:00")
    private LocalDateTime saleStart;

    @Schema(description = "停售时间，为空表示不限", example = "2026-12-20 18:00:00")
    private LocalDateTime saleEnd;
}
