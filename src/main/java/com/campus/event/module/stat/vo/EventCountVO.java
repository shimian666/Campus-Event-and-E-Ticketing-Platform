package com.campus.event.module.stat.vo;

import lombok.Data;

/**
 * 按状态统计的活动数量，组织者概览与平台概览共用（文档 13.4.1 的 eventCount）。
 *
 * <p>只读模型直接由聚合 SQL 填充，四个值都在同一条语句里用 SUM(CASE WHEN ...) 算出，
 * 不查明细再在 Java 里数。COALESCE 兜住「一条活动都没有」时 SUM 返回 NULL 的情况。
 */
@Data
public class EventCountVO {

    private long draft;

    private long published;

    private long finished;

    private long cancelled;
}
