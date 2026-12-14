package com.campus.event.module.ticket.dto;

import com.campus.event.module.ticket.enums.TicketStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 上架 / 下架入参（文档 8.3 第 6 条的 PATCH /api/ticket-types/{id}/status）。
 *
 * <p>只接受 ON_SALE 与 OFFLINE：SOLD_OUT 由库存自动维护，传它会被 Service 拒绝。
 */
@Data
public class TicketStatusRequest {

    @NotNull(message = "票种状态不能为空")
    private TicketStatus status;
}
