package com.campus.event.module.checkin.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 手动补签的出参（文档 11.3 第 5 条）。
 */
@Data
@Schema(description = "手动补签出参，含补签后的报名状态与签到时间")
public class ManualCheckinVO {

    @Schema(description = "报名 ID", example = "1")
    private Long registrationId;

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "补签后的报名状态，取值 REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "CHECKED_IN")
    private RegistrationStatus status;

    @Schema(description = "签到时间", example = "2026-12-20 19:00:00")
    private LocalDateTime checkInTime;

    /** 本次调用是否真的完成了签到；已签到过时返回 false */
    @Schema(description = "本次调用是否真的完成了签到，已签到过时为 false", example = "true")
    private boolean changed;
}
