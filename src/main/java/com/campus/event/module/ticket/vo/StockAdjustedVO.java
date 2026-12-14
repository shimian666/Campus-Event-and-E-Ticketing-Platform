package com.campus.event.module.ticket.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 调整库存的返回（文档 8.4.3 的 {@code data: { id, totalStock, availableStock }}）。
 */
@Schema(description = "调整库存返回结果")
public record StockAdjustedVO(
        @Schema(description = "票种 ID", example = "1")
        Long id,
        @Schema(description = "调整后的库存总量", example = "100")
        Integer totalStock,
        @Schema(description = "调整后的可售余量", example = "90")
        Integer availableStock) {
}
