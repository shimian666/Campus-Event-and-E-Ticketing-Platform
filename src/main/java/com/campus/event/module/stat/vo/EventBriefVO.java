package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 活动归属校验用的最小投影：只要 id、标题、组织者。
 *
 * <p>统计模块不 import 活动模块的 Entity（文档 13.1 的松耦合要求），
 * 需要判断「是不是本人活动」时只查这三列。
 */
@Data
@Schema(description = "活动归属校验用的最小投影，只含 ID、标题与组织者")
public class EventBriefVO {

    @Schema(description = "活动 ID", example = "1")
    private Long id;

    @Schema(description = "活动标题", example = "2026 校园歌手大赛")
    private String title;

    @Schema(description = "活动组织者用户 ID", example = "1")
    private Long organizerId;
}
