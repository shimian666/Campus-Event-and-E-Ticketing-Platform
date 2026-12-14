package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 时间冲突判定结果（文档 14.5.4）。
 *
 * <p>没有任何冲突时冲突接口返回 null，工具据此返回 {@code conflict=false}；
 * 这条判定同时供 createRegistration 在生成摘要前复查一次。
 */
@Data
@Schema(description = "报名时间冲突判定结果")
public class AgentConflictVO {

    @Schema(description = "与之冲突的报名 id", example = "1")
    private Long registrationId;

    @Schema(description = "冲突报名的活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "冲突报名的场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "冲突场次的开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "冲突场次的结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;
}
