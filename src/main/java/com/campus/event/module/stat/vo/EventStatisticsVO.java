package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * GET /api/organizer/events/{id}/statistics 的响应体。
 *
 * <p>字段命名沿用 11.4.3 到场统计与本模块 13.4.1 概览的既有写法（registrationCount / checkInCount /
 * attendRate），前端两处置信同一套名字，不再为这个接口另起一套。
 */
@Data
@Schema(description = "单活动统计响应体，含场次与票种两个维度的分布")
public class EventStatisticsVO {

    @Schema(description = "活动 ID", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "2026 校园歌手大赛")
    private String eventTitle;

    @Schema(description = "有效报名数", example = "120")
    private long registrationCount;

    @Schema(description = "已签到人数", example = "85")
    private long checkInCount;

    /** 到场率，两位小数字符串，分母为 0 时 "0.00" */
    @Schema(description = "到场率，两位小数字符串，分母为 0 时为 0.00", example = "85.50")
    private String attendRate;

    @Schema(description = "已取消报名数", example = "5")
    private long cancelledCount;

    @Schema(description = "已退票报名数", example = "3")
    private long refundedCount;

    @Schema(description = "按场次统计的分布")
    private List<SessionStatVO> bySession;

    @Schema(description = "按票种统计的分布")
    private List<TicketTypeStatVO> byTicketType;
}
