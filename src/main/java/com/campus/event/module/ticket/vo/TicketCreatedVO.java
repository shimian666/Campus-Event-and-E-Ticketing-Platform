package com.campus.event.module.ticket.vo;

/**
 * 创建票种的返回（文档 8.4.1 的 {@code data: { id, availableStock }}）。
 *
 * <p>availableStock 初始等于 totalStock，仍然显式返回：前端创建后直接渲染库存条，不用再查一次。
 */
public record TicketCreatedVO(Long id, Integer availableStock) {
}
