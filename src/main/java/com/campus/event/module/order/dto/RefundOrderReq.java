package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 退款申请（POST /api/orders/{id}/refund）。
 * <p>
 * 只有一个可选原因字段，会写进 audit_log.detail（文档 10.4.5 的样例：
 * 「退款 68.00 元，原因：用户申请」）。留空时按「用户申请」处理，
 * 不让前端因为「没填原因」而多一条必填校验——退款是售后动作，用户往往只想点一下。
 */
@Data
@Schema(description = "退款申请")
public class RefundOrderReq {

    @Size(max = 200, message = "退款原因不能超过 200 字")
    @Schema(description = "退款原因，可空", example = "行程冲突")
    private String reason;
}
