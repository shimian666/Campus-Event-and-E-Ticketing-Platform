package com.campus.event.module.notice.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待发开场提醒的报名投影（文档 18.1 的 EventRemindTask）。
 *
 * <p>只取拼文案需要的列：活动与场次标题、开场时间、场地快照。
 * 不 JOIN 用户表——通知只按 user_id 写，文案里不出现姓名，
 * 也就没有脱敏问题。
 */
@Schema(description = "待发开场提醒的报名投影，只含拼文案需要的列")
@Data
public class RemindTargetVO {

    @Schema(description = "报名记录 ID", example = "1")
    private Long registrationId;

    @Schema(description = "接收提醒的用户 ID", example = "1")
    private Long userId;

    @Schema(description = "活动 ID", example = "1")
    private Long eventId;

    @Schema(description = "活动标题")
    private String eventTitle;

    @Schema(description = "场次名称")
    private String sessionTitle;

    @Schema(description = "场地名称快照")
    private String venueName;

    @Schema(description = "场次开场时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;
}
