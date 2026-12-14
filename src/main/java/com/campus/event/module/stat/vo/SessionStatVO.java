package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 单活动按场次的分布。attendRate 由 Service 按「签到 / 报名」补算，
 * SQL 只出两个计数，避免在数据库里拼百分号字符串。
 */
@Data
@Schema(description = "单活动按场次的分布")
public class SessionStatVO {

    @Schema(description = "场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "决赛场")
    private String title;

    @Schema(description = "场次容量（名额上限）", example = "120")
    private int capacity;

    @Schema(description = "已占位名额数，可能大于报名数", example = "120")
    private int booked;

    @Schema(description = "有效报名数", example = "120")
    private long registrationCount;

    @Schema(description = "已签到人数", example = "85")
    private long checkInCount;

    /** 两位小数字符串，分母为 0 时 "0.00" */
    @Schema(description = "到场率，两位小数字符串，分母为 0 时为 0.00", example = "85.50")
    private String attendRate;
}
