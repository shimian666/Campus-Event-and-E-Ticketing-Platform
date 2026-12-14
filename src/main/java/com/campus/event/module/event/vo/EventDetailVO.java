package com.campus.event.module.event.vo;

import com.campus.event.module.event.enums.EventCategory;
import com.campus.event.module.event.enums.EventStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动详情（文档 6.4.2），由 Service 组装：
 * 主表 + 组织者摘要 + 场次 + 票种余量 + 本人的有效报名。
 */
@Data
@Schema(description = "活动详情")
public class EventDetailVO {

    @Schema(description = "活动 ID", example = "1")
    private Long id;

    @Schema(description = "活动标题", example = "校园人工智能讲座")
    private String title;

    @Schema(description = "封面图片地址", example = "/uploads/cover/ai-lecture.jpg")
    private String coverUrl;

    @Schema(description = "活动分类，取值 LECTURE / CONTEST / SHOW / CLUB", example = "LECTURE")
    private EventCategory category;

    /** 出参拆成数组，列表出参是逗号串，两处口径不同是有意的（文档示例） */
    @Schema(description = "标签数组", example = "[科技,讲座]")
    private List<String> tags;

    @Schema(description = "活动简介", example = "邀请业界专家分享大模型在校园场景的落地实践")
    private String summary;

    @Schema(description = "活动详情正文", example = "面向全校学生的专题讲座，含现场答疑与实操演示。")
    private String description;

    @Schema(description = "参与须知", example = "请提前 15 分钟入场，凭学生证签到。")
    private String notice;

    @Schema(description = "场地名称", example = "图书馆报告厅")
    private String venueName;

    @Schema(description = "活动开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "活动结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "活动状态，取值 DRAFT / PUBLISHED / FINISHED / CANCELLED", example = "PUBLISHED")
    private EventStatus status;

    @Schema(description = "组织者摘要")
    private OrganizerBriefVO organizer;

    @Schema(description = "活动下的场次列表，含各场次票种余量", example = "[1,2]")
    private List<EventSessionVO> sessions;

    /** 未登录或没有有效报名时为 null */
    @Schema(description = "本人的有效报名摘要，未登录或无有效报名时为 null")
    private MyRegistrationVO myRegistration;
}
