package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 退款入参（文档 10.4.5 的 POST /api/orders/{id}/refund）。
 *
 * <p>本项目退款即时通过，reason 只进审计日志的 detail，不影响流程。
 */
@Data
@Schema(description = "退款入参")
public class RefundRequest {

    @Size(max = 200, message = "退款原因最长 200 个字符")
    @Schema(description = "退款原因，最长 200 个字符，仅记入审计日志", example = "临时有事无法参加")
    private String reason;
}
