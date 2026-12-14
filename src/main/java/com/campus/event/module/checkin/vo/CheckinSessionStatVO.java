package com.campus.event.module.checkin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 到场统计的场次分布（文档 11.4.3 的 bySession）。
 *
 * <p>capacity 与 booked 并列给出：两者差额是「已下单未支付」，
 * 与报名数不相等是正常现象，页面标注口径即可（文档 17.4 已知限制）。
 */
@Data
@Schema(description = "到场统计的场次分布")
public class CheckinSessionStatVO {

    @Schema(description = "场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "决赛场")
    private String title;

    @Schema(description = "场次容量（名额上限）", example = "120")
    private int capacity;

    @Schema(description = "已占位名额数，可能大于报名数", example = "120")
    private int booked;

    @Schema(description = "有效报名数，含已报名与已签到", example = "120")
    private long registrationCount;

    @Schema(description = "已签到人数", example = "85")
    private long checkInCount;

    /** 两位小数字符串，分母为 0 时 "0.00" */
    @Schema(description = "到场率，两位小数字符串，分母为 0 时为 0.00", example = "85.50")
    private String attendanceRate;
}
