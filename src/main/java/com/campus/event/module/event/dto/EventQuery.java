package com.campus.event.module.event.dto;

import com.campus.event.module.event.enums.EventCategory;
import com.campus.event.module.event.enums.EventStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 活动列表查询条件（文档 6.4.1 的 GET /api/events）。
 *
 * <p>status 与 organizerId 不是谁传都生效：Service 会按当前身份重新计算
 * ——匿名与参与者强制 status=PUBLISHED，组织者传非 PUBLISHED 时只能看自己的，
 * 只有管理员能按任意 status / organizerId 组合查。
 */
@Data
@Schema(description = "活动列表查询条件")
public class EventQuery {

    @Schema(description = "活动分类筛选，可空", example = "LECTURE")
    private EventCategory category;

    /** 标题模糊匹配，可空；Service 里 trim 并限制 ≤50 */
    @Schema(description = "标题模糊匹配关键词，可空，最长 50 字", example = "讲座")
    private String keyword;

    /** 按 event_info.start_time 过滤，含当天 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Schema(description = "起始日期（含当天），格式 yyyy-MM-dd", example = "2026-12-20")
    private LocalDate startDate;

    /** 含当天：SQL 用 &lt; endDate + 1 天实现闭区间 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Schema(description = "结束日期（含当天），格式 yyyy-MM-dd", example = "2026-12-27")
    private LocalDate endDate;

    @Schema(description = "活动状态筛选；匿名与参与者会被强制为 PUBLISHED，仅管理员可任意指定", example = "PUBLISHED")
    private EventStatus status;

    @Schema(description = "组织者用户 ID，仅管理员传值生效", example = "1")
    private Long organizerId;

    @Schema(description = "页码，从 1 开始", example = "1")
    private int page = 1;

    @Schema(description = "每页条数", example = "10")
    private int size = 10;

    /** 排序，格式「字段名,asc|desc」；白名单 startTime、createdAt，缺省 startTime,asc */
    @Schema(description = "排序，格式「字段名,asc|desc」，字段白名单 startTime、createdAt", example = "startTime,asc")
    private String sort;
}
