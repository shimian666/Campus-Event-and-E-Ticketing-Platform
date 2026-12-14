package com.campus.event.module.checkin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 场次维度的到场统计项。
 * <p>
 * booked 与 registrationCount 口径不同（booked 含已下单未支付），前端并列展示时需标注，
 * 详见 {@link com.campus.event.module.checkin.dto.SessionStatRow} 的注释。
 */
@Data
@Schema(description = "场次维度到场统计")
public class SessionStatVO {

    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @Schema(description = "场次名称", example = "第一场 19:00")
    private String title;

    @Schema(description = "场次容量", example = "200")
    private Integer capacity;

    @Schema(description = "已占位人数（含已下单未支付）", example = "120")
    private Integer booked;

    @Schema(description = "有效报名数", example = "118")
    private Long registrationCount;

    @Schema(description = "已签到数", example = "101")
    private Long checkInCount;

    @Schema(description = "到场率，字符串两位小数", example = "85.59")
    private String attendanceRate;
}
