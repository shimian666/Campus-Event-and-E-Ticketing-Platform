package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 支付回调结果（POST /api/payments/callback，文档 10.4.3）。
 * <p>
 * 回调**永远返回 code=0**，用 duplicated 表达「这条消息是不是重复投递」。
 * 原因：支付网关把任何非成功响应都当成「没收到」，会按退避策略无限重试；
 * 重复回调是常态（网关最多重投 8 次），服务端必须幂等地回 200。
 */
@Data
@Schema(description = "支付回调结果")
public class CallbackResultVO {

    @Schema(description = "true 表示这条回调此前已处理过（重复投递），本次未做任何变更", example = "false")
    private boolean duplicated;

    @Schema(description = "订单 id", example = "77")
    private Long orderId;

    /** 两个字段一起表达「这条消息的结果」，所以给一个成对构造的工厂，避免调用点各拼一次 */
    public static CallbackResultVO of(boolean duplicated, Long orderId) {
        CallbackResultVO vo = new CallbackResultVO();
        vo.setDuplicated(duplicated);
        vo.setOrderId(orderId);
        return vo;
    }
}
