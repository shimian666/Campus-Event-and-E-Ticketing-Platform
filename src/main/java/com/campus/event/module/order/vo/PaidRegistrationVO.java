package com.campus.event.module.order.vo;

import lombok.Data;

/**
 * 支付成功后回带的报名摘要（文档 10.4.2 成功示例里的 registration 段）。
 *
 * <p>不复用 M6 的 RegistrationCreatedVO：这里只需要让前端跳转票夹的四项，
 * 带出整份报名信息会把「订单接口」变成「报名接口」的复制品。
 */
@Data
public class PaidRegistrationVO {

    private Long id;

    private String registrationNo;

    private String ticketCode;

    private String status;
}
