package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 支付成功后的报名摘要（文档 10.4.2 的 {@code data.registration}）。
 * <p>
 * 只回四个字段：前端拿 registrationId 跳票夹、拿 ticketCode 直接展示二维码。
 * 不复用 M6 的 TicketVO：票面要脱敏姓名、参与须知等，支付响应里不需要，
 * 多查一次 JOIN 纯属浪费（支付是高频写路径）。
 */
@Data
@Schema(description = "支付后的报名摘要")
public class RegistrationBriefVO {

    @Schema(description = "报名 id", example = "209")
    private Long id;

    @Schema(description = "报名单号", example = "R20261213000209")
    private String registrationNo;

    @Schema(description = "电子票码", example = "EVT8M2N6R4TC9W1Z5")
    private String ticketCode;

    @Schema(description = "报名状态", example = "REGISTERED")
    private String status;
}
