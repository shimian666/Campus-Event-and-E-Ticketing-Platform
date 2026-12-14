package com.campus.event.module.checkin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 活动归属与标题，供 M8 做「ORGANIZER 本人 / CHECKER / ADMIN」判定与统计出参。
 */
@Data
@Schema(description = "活动归属与标题，用于权限判定与统计数据")
public class CheckinEventBriefVO {

    @Schema(description = "活动 ID", example = "1")
    private Long id;

    @Schema(description = "活动标题", example = "2026 校园歌手大赛")
    private String title;

    @Schema(description = "活动组织者用户 ID", example = "1")
    private Long organizerId;
}
