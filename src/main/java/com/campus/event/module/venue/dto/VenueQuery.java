package com.campus.event.module.venue.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 场地列表查询条件（文档 5.4.1 的 GET /api/venues）。
 *
 * <p>page / size 的兜底在 PageResult.toPage 里做，这里只给默认值；
 * 非法 sort 由 SortWhitelist 拒成 10001，白名单见 VenueSortField。
 */
@Schema(description = "场地列表查询条件")
@Data
public class VenueQuery {

    /** 同时模糊匹配 name 与 building，可空；Service 里 trim 并限制 ≤50 */
    @Schema(description = "关键词，同时模糊匹配名称与楼栋，可空，最长 50 个字符")
    private String keyword;

    /** 楼栋精确匹配，可空 */
    @Schema(description = "楼栋，精确匹配，可空")
    private String building;

    /** 容量下限，可空；用于「至少坐 200 人」的筛选 */
    @Schema(description = "容量下限，可空，用于筛出「至少坐 N 人」的场地", example = "200")
    private Integer minCapacity;

    @Schema(description = "页码，小于 1 时按 1 处理", example = "1")
    private int page = 1;

    @Schema(description = "每页条数，上限 100", example = "10")
    private int size = 10;

    /** 排序，格式「字段名,asc|desc」；白名单 capacity、name、createdAt，缺省 createdAt,desc */
    @Schema(description = "排序，格式「字段名,asc|desc」，白名单 capacity、name、createdAt，缺省 createdAt,desc",
            example = "createdAt,desc")
    private String sort;
}
