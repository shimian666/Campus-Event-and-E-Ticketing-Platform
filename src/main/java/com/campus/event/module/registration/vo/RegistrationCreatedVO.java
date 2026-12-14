package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报名成功的返回体（文档 9.4.1 的成功示例）。
 *
 * <p>这是唯一会带出 ticketCode 的「报名」响应：前端拿到后直接渲染成功页，
 * 二维码图片仍然走 /api/registrations/{id}/qrcode。
 */
@Data
@Schema(description = "报名成功返回体")
public class RegistrationCreatedVO {

    @Schema(description = "报名 id", example = "1")
    private Long id;

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "票码", example = "TC20261220000001")
    private String ticketCode;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "场次 id", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime sessionStartTime;

    @Schema(description = "票种 id", example = "1")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "票种金额，单位元", example = "120.00")
    private BigDecimal amount;

    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "REGISTERED")
    private RegistrationStatus status;

    @Schema(description = "报名创建时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;
}
