package com.campus.event.module.checkin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 活动到场统计（GET /api/checkin/statistics，文档 11.4.3）。
 * <p>
 * 到场率是**字符串两位小数**，不是 double：前端直接显示，避免 81.72000000000001 这种尾巴；
 * 分母为 0 时返回 "0.00" 而不是 null，否则前端会显示 NaN（文档明确要求）。
 */
@Data
@Schema(description = "活动到场统计")
public class CheckinStatisticsVO {

    @Schema(description = "活动 id", example = "21")
    private Long eventId;

    @Schema(description = "活动标题", example = "人工智能前沿讲座")
    private String eventTitle;

    @Schema(description = "有效报名数（REGISTERED + CHECKED_IN）", example = "186")
    private Long registrationCount;

    @Schema(description = "已签到数", example = "152")
    private Long checkInCount;

    @Schema(description = "到场率，字符串两位小数", example = "81.72")
    private String attendanceRate;

    @Schema(description = "已取消数", example = "12")
    private Long cancelledCount;

    @Schema(description = "已退票数", example = "3")
    private Long refundedCount;

    @Schema(description = "按场次拆分")
    private List<SessionStatVO> bySession;

    @Schema(description = "按票种拆分")
    private List<TicketTypeStatVO> byTicketType;
}
