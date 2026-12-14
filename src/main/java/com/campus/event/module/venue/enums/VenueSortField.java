package com.campus.event.module.venue.enums;

import com.campus.event.common.query.SortField;

/**
 * GET /api/venues 允许的排序字段（文档 5.4.1：capacity、name、createdAt）。
 *
 * <p>只开这三个：场地列表的用途是挑场地，按容量筛、按名称找、按录入时间看新增。
 * 非法字段由 {@link com.campus.event.common.query.SortWhitelist} 拒成 10001。
 */
public enum VenueSortField implements SortField {

    CAPACITY("capacity", "capacity"),
    NAME("name", "name"),
    CREATED_AT("createdAt", "created_at");

    private final String field;
    private final String column;

    VenueSortField(String field, String column) {
        this.field = field;
        this.column = column;
    }

    @Override
    public String field() {
        return field;
    }

    @Override
    public String column() {
        return column;
    }
}
