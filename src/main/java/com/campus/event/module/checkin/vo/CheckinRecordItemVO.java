package com.campus.event.module.checkin.vo;

import com.campus.event.module.checkin.enums.CheckinResult;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 核验记录列表项（文档 11.3 第 2 条）。
 *
 * <p>失败记录的 registrationId 与 holderName 为空——失败记录按设计不关联报名，
 * 前端显示票码、结果与文案即可。
 */
@Data
@Schema(description = "核验记录列表项，失败记录的报名 ID 与持票人姓名为空")
public class CheckinRecordItemVO {

    @Schema(description = "核验记录 ID", example = "1")
    private Long id;

    @Schema(description = "被扫描的票码", example = "TC20261220000001")
    private String ticketCode;

    @Schema(description = "关联的报名 ID，失败记录为空", example = "1")
    private Long registrationId;

    /** 持票人脱敏姓名，失败记录为空 */
    @Schema(description = "持票人脱敏姓名，失败记录为空", example = "张*")
    private String holderName;

    @Schema(description = "核验结果，取值 SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION", example = "SUCCESS")
    private CheckinResult result;

    @Schema(description = "核验结果对应的提示文案", example = "核验成功，已入场")
    private String message;

    @Schema(description = "扫码设备标识", example = "iPad-Safari")
    private String deviceInfo;

    @Schema(description = "核验员用户 ID", example = "1")
    private Long checkerId;

    /** 核验员姓名，取自 sys_user.real_name */
    @Schema(description = "核验员姓名，取自 sys_user.real_name", example = "李四")
    private String checkerName;

    @Schema(description = "核验所属场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "核验所属场次标题", example = "决赛场")
    private String sessionTitle;

    @Schema(description = "核验发生时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;
}
