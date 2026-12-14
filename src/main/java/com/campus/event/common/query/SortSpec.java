package com.campus.event.common.query;

/**
 * 白名单校验通过后的排序结果。
 *
 * <p>{@code column} 只可能是枚举常量里写死的列名，不来自请求参数，
 * 因此可以安全地拼进 ORDER BY（文档 19.1 S9）。仍需拼 SQL 的场景直接用 {@link #orderBy()}，
 * 拼出来的串只有「列名 + 方向」两种合法形状。
 */
public record SortSpec(String column, boolean ascending) {

    public String direction() {
        return ascending ? "ASC" : "DESC";
    }

    public String orderBy() {
        return column + " " + direction();
    }
}
