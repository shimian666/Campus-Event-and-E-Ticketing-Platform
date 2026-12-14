package com.campus.event.module.event.enums;

import com.campus.event.common.query.SortField;

/**
 * 活动列表与「我的活动」允许的排序字段（文档 6.4.1：startTime、createdAt）。
 *
 * <p>列名带表别名 e：活动列表 SQL 是自定义 XML，主表固定起别名 e，
 * 不带前缀的 ORDER BY 在将来加 JOIN 时会撞列名。
 */
public enum EventSortField implements SortField {

    START_TIME("startTime", "e.start_time"),
    CREATED_AT("createdAt", "e.created_at");

    private final String field;
    private final String column;

    EventSortField(String field, String column) {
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
