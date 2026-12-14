package com.campus.event.module.checkin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 手动补签请求（POST /api/checkin/manual，文档 11.2「为无法扫码的用户人工签到，留审计」）。
 * <p>
 * 用 registrationId 而不是票码：补签的现场场景是「手机没电/二维码刷不出来」，
 * 核验员手上有的是名单而不是一串码，名单里点一条即可。
 */
@Data
@Schema(description = "手动补签请求")
public class ManualCheckinReq {

    @NotNull(message = "报名 id 不能为空")
    @Schema(description = "要补签的报名 id", example = "208", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long registrationId;

    @Size(max = 200, message = "补签原因不能超过 200 个字符")
    @Schema(description = "补签原因，写进核验记录与审计日志，便于事后核对", example = "手机没电，凭校园卡核对名单")
    private String reason;
}
