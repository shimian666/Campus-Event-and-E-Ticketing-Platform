package com.campus.event.module.event.dto;

import com.campus.event.module.event.enums.EventStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 「我发布的活动」列表条件（文档 6.4.7 的 GET /api/organizer/events）。
 *
 * <p>organizerId 不开放：它永远等于当前登录用户，由 Service 从 JWT 取。
 * 按状态分组的计数在 M10 的 GET /api/organizer/overview 里，本接口只负责列表。
 */
@Data
@Schema(description = "我发布的活动列表查询条件")
public class OrganizerEventQuery {

    @Schema(description = "按活动状态筛选，可空表示全部", example = "DRAFT")
    private EventStatus status;

    @Schema(description = "页码，从 1 开始", example = "1")
    private int page = 1;

    @Schema(description = "每页条数", example = "10")
    private int size = 10;

    /** 排序白名单与公开列表一致：startTime、createdAt；缺省 createdAt,desc（新建的在前） */
    @Schema(description = "排序，格式「字段名,asc|desc」，字段白名单 startTime、createdAt", example = "createdAt,desc")
    private String sort;
}
