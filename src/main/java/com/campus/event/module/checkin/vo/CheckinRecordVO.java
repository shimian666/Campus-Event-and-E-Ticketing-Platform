package com.campus.event.module.checkin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 核验记录列表项（GET /api/checkin/records）。
 * <p>
 * 失败记录没有持票人（registration_id 为 NULL），holderName 就留空——
 * 前端要能接受“一条记录只有票码和结果”，这是追溯失败扫码的必要形态。
 */
@Data
@Schema(description = "核验记录列表项")
public class CheckinRecordVO {

    @Schema(description = "记录 id", example = "9001")
    private Long id;

    @Schema(description = "票码", example = "EVT7K3M9Q2XB5N8")
    private String ticketCode;

    @Schema(description = "报名 id，失败记录为 null", example = "208")
    private Long registrationId;

    @Schema(description = "活动 id", example = "21")
    private Long eventId;

    @Schema(description = "活动标题", example = "人工智能前沿讲座")
    private String eventTitle;

    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场 19:00")
    private String sessionTitle;

    @Schema(description = "持票人脱敏姓名", example = "熊*")
    private String holderName;

    @Schema(description = "核验结果", example = "SUCCESS")
    private String result;

    @Schema(description = "提示文案", example = "核验成功")
    private String message;

    @Schema(description = "核验人姓名", example = "李核验")
    private String checkerName;

    @Schema(description = "设备标识", example = "iPad-Safari")
    private String deviceInfo;

    @Schema(description = "扫码时间", example = "2026-12-20 18:52:10")
    private String createdAt;
}
