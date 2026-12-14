package com.campus.event.module.checkin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 到场统计（文档 11.4.3）。
 *
 * <p>字段名与文档一致：到场率叫 attendanceRate（M10 的组织者概览用 attendRate），
 * 两个接口各自对齐自己那一节的示例，不强行统一。
 */
@Data
@Schema(description = "单活动到场统计，含场次与票种两个维度的分布")
public class CheckinStatisticsVO {

    @Schema(description = "活动 ID", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "2026 校园歌手大赛")
    private String eventTitle;

    /** 有效报名数：REGISTERED + CHECKED_IN */
    @Schema(description = "有效报名数，即 REGISTERED + CHECKED_IN", example = "120")
    private long registrationCount;

    @Schema(description = "已签到人数", example = "85")
    private long checkInCount;

    /** 到场率，两位小数字符串，分母为 0 时 "0.00" */
    @Schema(description = "到场率，两位小数字符串，分母为 0 时为 0.00", example = "85.50")
    private String attendanceRate;

    @Schema(description = "已取消报名数", example = "5")
    private long cancelledCount;

    @Schema(description = "已退票报名数", example = "3")
    private long refundedCount;

    @Schema(description = "按场次统计的到场分布")
    private List<CheckinSessionStatVO> bySession;

    @Schema(description = "按票种统计的到场分布")
    private List<CheckinTicketTypeStatVO> byTicketType;
}
