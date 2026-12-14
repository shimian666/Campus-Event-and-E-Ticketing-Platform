package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 支付成功后回带的报名摘要（文档 10.4.2 成功示例里的 registration 段）。
 *
 * <p>不复用 M6 的 RegistrationCreatedVO：这里只需要让前端跳转票夹的四项，
 * 带出整份报名信息会把「订单接口」变成「报名接口」的复制品。
 */
@Data
@Schema(description = "支付成功后回带的报名摘要")
public class PaidRegistrationVO {

    @Schema(description = "报名 id", example = "1")
    private Long id;

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "票码", example = "TC20261220000001")
    private String ticketCode;

    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "REGISTERED")
    private String status;
}
