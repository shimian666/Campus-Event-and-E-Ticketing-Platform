package com.campus.event.module.order.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 退款入参（文档 10.4.5 的 POST /api/orders/{id}/refund）。
 *
 * <p>本项目退款即时通过，reason 只进审计日志的 detail，不影响流程。
 */
@Data
public class RefundRequest {

    @Size(max = 200, message = "退款原因最长 200 个字符")
    private String reason;
}
