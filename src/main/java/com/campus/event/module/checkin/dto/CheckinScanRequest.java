package com.campus.event.module.checkin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 扫码核验入参（文档 11.4.1）。
 *
 * <p>sessionId 必填而不是从票码反推：检票口进入页面时先选定「我今天在哪一场检票」，
 * 判定顺序里的「场次不符」才有依据；缺了它，拿错场次的票会被误放行。
 */
@Data
@Schema(description = "扫码核验入参，票码与检票场次均必填")
public class CheckinScanRequest {

    /** 扫码得到的原始内容，就是 registration.ticket_code（≤64） */
    @NotBlank(message = "ticketCode 不能为空")
    @Size(max = 64, message = "ticketCode 最长 64 个字符")
    @Schema(description = "扫码得到的票码，即 registration.ticket_code，最长 64 个字符", example = "TC20261220000001")
    private String ticketCode;

    /** 检票口对应的场次 */
    @NotNull(message = "sessionId 不能为空")
    @Schema(description = "检票口当前所在的场次 ID", example = "1")
    private Long sessionId;

    /** 设备标识，如「iPad-Safari」「Redmi-Note12-Chrome」，用于纠纷追溯 */
    @Size(max = 128, message = "deviceInfo 最长 128 个字符")
    @Schema(description = "设备标识，用于纠纷追溯，最长 128 个字符", example = "iPad-Safari")
    private String deviceInfo;
}
