package com.campus.event.module.ticket.vo;

/**
 * 调整库存的返回（文档 8.4.3 的 {@code data: { id, totalStock, availableStock }}）。
 */
public record StockAdjustedVO(Long id, Integer totalStock, Integer availableStock) {
}
