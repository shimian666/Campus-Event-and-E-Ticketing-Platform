package com.campus.event.module.ticket.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 创建票种的返回（文档 8.4.1 的 {@code data: { id, availableStock }}）。
 *
 * <p>availableStock 初始等于 totalStock，仍然显式返回：前端创建后直接渲染库存条，不用再查一次。
 */
@Schema(description = "创建票种返回结果")
public record TicketCreatedVO(
        @Schema(description = "票种 ID", example = "1")
        Long id,
        @Schema(description = "初始可售余量，等于总库存", example = "100")
        Integer availableStock) {
}
