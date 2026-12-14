package com.campus.event.module.checkin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 扫码核验请求（POST /api/checkin/scan，文档 11.4.1）。
 * <p>
 * sessionId 必须由前端带上来，不允许后端「按票反查场次」——核验台的语义是
 * 「我在第一场检票口」，拿别的场次的票来扫就该报 WRONG_SESSION，
 * 由票反推场次会让场次校验永远成立，等于没校验。
 */
@Data
@Schema(description = "扫码核验请求")
public class CheckinScanReq {

    @NotBlank(message = "票码不能为空")
    @Size(max = 64, message = "票码不能超过 64 个字符")
    @Schema(description = "扫码得到的原始内容（二维码里就是 ticket_code）", example = "EVT7K3M9Q2XB5N8",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String ticketCode;

    @NotNull(message = "场次不能为空")
    @Schema(description = "当前检票口对应的场次 id，核验员进页面时选定", example = "31",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private Long sessionId;

    @Size(max = 128, message = "设备信息不能超过 128 个字符")
    @Schema(description = "设备标识，用于纠纷追溯", example = "iPad-Safari")
    private String deviceInfo;
}
