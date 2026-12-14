package com.campus.event.common.result;

import lombok.Getter;

import java.util.List;

/**
 * 统一分页对象（文档 3.3 分页约定）。
 * <p>
 * 前端只认这五个字段：records / total / page / size / pages。
 * size 上限与 page 下限在 Service 里做归一化（文档要求「超过按 100 处理」而不是报错）。
 */
@Getter
public class PageResult<T> {

    private final List<T> records;
    private final long total;
    private final int page;
    private final int size;
    private final int pages;

    private PageResult(List<T> records, long total, int page, int size) {
        this.records = records;
        this.total = total;
        this.page = page;
        this.size = size;
        this.pages = size <= 0 ? 0 : (int) ((total + size - 1) / size);
    }

    public static <T> PageResult<T> of(List<T> records, long total, int page, int size) {
        return new PageResult<>(records, total, page, size);
    }

    public static <T> PageResult<T> empty(int page, int size) {
        return new PageResult<>(List.of(), 0L, page, size);
    }
}
