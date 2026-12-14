package com.campus.event.module.event.dto;

import com.campus.event.module.event.enums.EventCategory;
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
public class EventUpdateRequest {

    @Size(min = 2, max = 200, message = "活动标题长度需在 2—200 字之间")
    private String title;

    private EventCategory category;

    @Size(max = 512, message = "封面地址不能超过 512 个字符")
    private String coverUrl;

    @Size(max = 255, message = "标签不能超过 255 个字符")
    private String tags;

    @Size(max = 500, message = "简介不能超过 500 个字符")
    private String summary;

    @Size(max = 20000, message = "活动详情不能超过 20000 字")
    private String description;

    @Size(max = 20000, message = "参与须知不能超过 20000 字")
    private String notice;

    @Size(max = 128, message = "场地名称不能超过 128 个字符")
    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;
}
