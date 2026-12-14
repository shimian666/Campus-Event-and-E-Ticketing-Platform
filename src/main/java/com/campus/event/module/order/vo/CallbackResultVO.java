package com.campus.event.module.order.vo;

import lombok.Data;

/**
 * 支付回调结果（文档 10.4.3 的两种成功示例）。
 *
 * <p>duplicated=true 表示这次是重复投递（幂等键命中或订单已支付），
 * 仍然返回 code=0：回调报错会引发网关无限重试，重复必须回成功。
 */
@Data
public class CallbackResultVO {

    private boolean duplicated;

    private Long orderId;

    /** 处理后的订单状态，重复投递时为当前状态 */
    private String status;

    public static CallbackResultVO duplicated(Long orderId, String status) {
        CallbackResultVO vo = new CallbackResultVO();
        vo.setDuplicated(true);
        vo.setOrderId(orderId);
        vo.setStatus(status);
        return vo;
    }

    public static CallbackResultVO accepted(Long orderId, String status) {
        CallbackResultVO vo = new CallbackResultVO();
        vo.setDuplicated(false);
        vo.setOrderId(orderId);
        vo.setStatus(status);
        return vo;
    }
}
