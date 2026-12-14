package com.campus.event.module.ticket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 调整库存入参（文档 8.4.3 的 POST /api/ticket-types/{id}/stock）。
 *
 * <p>delta 为正加库存、为负减库存，不能为 0（Service 校验）；
 * reason 必填，它会原样进 audit_log 的 detail，是课程要求「名额修改留审计」的证据。
 */
@Data
public class TicketStockAdjustRequest {

    @NotNull(message = "调整数量不能为空")
    private Integer delta;

    @NotBlank(message = "调整原因不能为空")
    @Size(max = 200, message = "调整原因最长 200 个字符")
    private String reason;
}
