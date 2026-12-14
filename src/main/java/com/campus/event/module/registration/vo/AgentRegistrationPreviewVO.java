package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报名预览（文档 14.5.5 的「只做校验不写库」结果）。
 *
 * <p>它是确认摘要的数据源：工具拿它拼 summary 与 detail，用户点确认后
 * 再由确认接口重新执行一次真正的报名，不复用这里的判断结果。
 */
@Data
@Schema(description = "报名预览结果（只做校验不写库）")
public class AgentRegistrationPreviewVO {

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

    @Schema(description = "场地名称，线上活动为空", example = "大学生活动中心")
    private String venueName;

    @Schema(description = "票种 id", example = "1")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    /** FREE / REALNAME */
    @Schema(description = "票种类型：FREE 免费票 / REALNAME 实名票", example = "FREE")
    private String ticketType;

    @Schema(description = "应付金额，单位元", example = "120.00")
    private BigDecimal amount;
}
