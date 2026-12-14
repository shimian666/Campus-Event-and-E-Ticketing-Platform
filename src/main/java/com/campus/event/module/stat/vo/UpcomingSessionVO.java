package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 组织者概览里的待开始场次（文档 13.6：start_time &gt; NOW() 且 status=OPEN，按开始时间升序取前 5）。
 */
@Data
@Schema(description = "组织者概览里的待开始场次")
public class UpcomingSessionVO {

    @Schema(description = "场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "所属活动标题", example = "2026 校园歌手大赛")
    private String eventTitle;

    @Schema(description = "场次标题", example = "决赛场")
    private String title;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "已占位名额数", example = "120")
    private int booked;

    @Schema(description = "场次容量（名额上限）", example = "120")
    private int capacity;
}
