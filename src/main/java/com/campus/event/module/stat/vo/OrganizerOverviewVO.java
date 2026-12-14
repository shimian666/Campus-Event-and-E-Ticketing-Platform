package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * GET /api/organizer/overview 的响应体，字段与文档 13.4.1 的示例逐字对齐。
 *
 * <p>口径提醒（文档 13.6）：registrationCount 是有效报名数，不含取消与退票；
 * 场次 booked 是占位计数，允许大于报名数，两者并列展示时页面需标注口径。
 */
@Data
@Schema(description = "组织者概览响应体，含活动数、报名数、到场率、待开始场次与近 7 天趋势")
public class OrganizerOverviewVO {

    @Schema(description = "活动数，按状态拆分")
    private EventCountVO eventCount;

    @Schema(description = "有效报名数，不含取消与退票", example = "120")
    private long registrationCount;

    @Schema(description = "已签到人数", example = "85")
    private long checkInCount;

    /** 到场率，两位小数字符串，如 "79.58" */
    @Schema(description = "到场率，两位小数字符串", example = "85.50")
    private String attendRate;

    @Schema(description = "待开始场次，按开始时间升序取前 5 条")
    private List<UpcomingSessionVO> upcomingSessions;

    @Schema(description = "近 7 天报名趋势，只含有报名的日期")
    private List<TrendPointVO> trend7d;
}
