package com.campus.event.common.result;

import lombok.Getter;

import java.util.List;

/**
 * 统一分页对象，字段与需求文档 3.3 节一致：records / total / page / size / pages。
 * 前端拦截器不做字段兜底，字段名与个数不可增删。
 */
@Getter
public class PageResult<T> {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;

    private final List<T> records;
    private final long total;
    private final int page;
    private final int size;
    private final int pages;

    private PageResult(List<T> records, long total, int page, int size, int pages) {
        this.records = records;
        this.total = total;
        this.page = page;
        this.size = size;
        this.pages = pages;
    }

    /**
     * 把 page/size 规整（page 小于 1 归 1，size 超过 100 按 100）并算出总页数，
     * 规整只在这一处发生，Controller 与 Service 不再各自裁剪。
     */
    public static <T> PageResult<T> of(List<T> records, long total, int page, int size) {
        int safePage = page < DEFAULT_PAGE ? DEFAULT_PAGE : page;
        int safeSize = size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        long safeTotal = Math.max(total, 0);
        int pages = (int) ((safeTotal + safeSize - 1) / safeSize);
        return new PageResult<>(records, safeTotal, safePage, safeSize, pages);
    }

    public static <T> PageResult<T> empty(int page, int size) {
        return of(List.of(), 0, page, size);
    }
}
