package com.campus.event.module.event.dto;

import com.campus.event.module.event.enums.EventCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 编辑活动入参（文档 6.4.4）。
 *
 * <p>所有字段可空：null 表示「这次不改」。已发布活动只允许改
 * coverUrl / summary / description / notice，其余字段传了且与原值不同会返回 30002
 * 并在 message 里指明字段名，不默默忽略。
 *
 * <p>空串是有意义的：description=""/notice="" 表示清空正文，Service 会真的写空串。
 */
@Data
@Schema(description = "编辑活动入参，字段为 null 表示不修改")
public class EventUpdateRequest {

    @Size(min = 2, max = 200, message = "活动标题长度需在 2—200 字之间")
    @Schema(description = "活动标题，2—200 字", example = "校园人工智能讲座（改期）")
    private String title;

    @Schema(description = "活动分类", example = "LECTURE")
    private EventCategory category;

    @Size(max = 512, message = "封面地址不能超过 512 个字符")
    @Schema(description = "封面图片地址，最长 512 个字符", example = "/uploads/cover/ai-lecture.jpg")
    private String coverUrl;

    @Size(max = 255, message = "标签不能超过 255 个字符")
    @Schema(description = "标签，逗号分隔，最长 255 个字符", example = "科技,讲座")
    private String tags;

    @Size(max = 500, message = "简介不能超过 500 个字符")
    @Schema(description = "活动简介，最长 500 个字符", example = "邀请业界专家分享大模型在校园场景的落地实践")
    private String summary;

    @Size(max = 20000, message = "活动详情不能超过 20000 字")
    @Schema(description = "活动详情正文，最长 20000 字；传空串表示清空", example = "面向全校学生的专题讲座，含现场答疑与实操演示。")
    private String description;

    @Size(max = 20000, message = "参与须知不能超过 20000 字")
    @Schema(description = "参与须知，最长 20000 字；传空串表示清空", example = "请提前 15 分钟入场，凭学生证签到。")
    private String notice;

    @Size(max = 128, message = "场地名称不能超过 128 个字符")
    @Schema(description = "场地名称，最长 128 个字符", example = "图书馆报告厅")
    private String venueName;

    @Schema(description = "活动开始时间，已发布活动不允许修改", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "活动结束时间，已发布活动不允许修改", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;
}
