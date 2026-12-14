package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 场次余量里的票种（文档 14.5.3 的 ticketTypes 元素）。
 * reason 只在不可售时有值，用来解释「为什么点了不能报」。
 */
@Data
@Schema(description = "场次余量里的票种")
public class AgentTicketStockVO {

    @Schema(description = "票种 ID", example = "1")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String name;

    @Schema(description = "票种类型，取值 FREE / PAID / REALNAME", example = "PAID")
    private String type;

    @Schema(description = "票价，两位小数字符串", example = "120.00")
    private BigDecimal price;

    @Schema(description = "剩余可用库存", example = "120")
    private Integer availableStock;

    @Schema(description = "是否在售，可报名为 true", example = "true")
    private boolean onSale;

    @Schema(description = "不可售原因，仅在售为 false 时有值", example = "票种已停售")
    private String reason;
}
