package com.campus.event.module.ticket.vo;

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
public class TicketAvailabilityVO {

    private Long ticketTypeId;

    private String name;

    private BigDecimal price;

    private Integer availableStock;

    private Integer totalStock;

    /** 当前是否可以下单 / 报名 */
    private boolean onSale;

    /** onSale 为 false 时的原因：已售罄 / 未开售 / 已停售 / 已下架 */
    private String reason;

    private LocalDateTime saleStart;

    private LocalDateTime saleEnd;
}
