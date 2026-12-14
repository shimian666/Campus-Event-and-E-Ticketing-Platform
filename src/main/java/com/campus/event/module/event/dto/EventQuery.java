package com.campus.event.module.event.dto;

import com.campus.event.module.event.enums.EventCategory;
import com.campus.event.module.event.enums.EventStatus;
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
public class EventQuery {

    private EventCategory category;

    /** 标题模糊匹配，可空；Service 里 trim 并限制 ≤50 */
    private String keyword;

    /** 按 event_info.start_time 过滤，含当天 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    /** 含当天：SQL 用 &lt; endDate + 1 天实现闭区间 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    private EventStatus status;

    private Long organizerId;

    private int page = 1;

    private int size = 10;

    /** 排序，格式「字段名,asc|desc」；白名单 startTime、createdAt，缺省 startTime,asc */
    private String sort;
}
