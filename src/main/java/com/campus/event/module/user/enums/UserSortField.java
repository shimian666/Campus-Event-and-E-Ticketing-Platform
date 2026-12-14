package com.campus.event.module.user.enums;

import com.campus.event.common.query.SortField;

/**
 * GET /api/users 允许的排序字段。
 *
 * <p>文档 3.3 要求列表接口统一接收 sort，且字段只走白名单；这里只开三个真正有用的：
 * id、username、createdAt。非法字段由 {@link com.campus.event.common.query.SortWhitelist} 拒成 10001。
 */
public enum UserSortField implements SortField {

    ID("id", "id"),
    USERNAME("username", "username"),
    CREATED_AT("createdAt", "created_at");

    private final String field;
    private final String column;

    UserSortField(String field, String column) {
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
