package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 智能体的「我的报名」条目（文档 14.5.4 的 items 元素）。
 *
 * <p>conflict 与 conflictWith 由服务端算：让模型自己比较区间既容易错，
 * 也没法在确认摘要里给出确定结论（文档 14.5.4 末尾）。
 */
@Data
@Schema(description = "智能体的我的报名条目")
public class AgentRegistrationVO {

    @Schema(description = "报名 id", example = "1")
    private Long registrationId;

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "场次 id", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "REGISTERED")
    private String status;

    /** 与清单内其他报名时间重叠 */
    @Schema(description = "是否与清单内其他报名时间重叠", example = "false")
    private boolean conflict;

    /** 与之冲突的报名 id，便于模型点名说明 */
    @Schema(description = "与之冲突的报名 id 列表")
    private List<Long> conflictWith = new ArrayList<>();
}
