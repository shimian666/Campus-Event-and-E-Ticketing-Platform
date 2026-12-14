package com.campus.event.common.result;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

import java.util.List;
import java.util.function.Function;

/**
 * 统一分页对象，字段与需求文档 3.3 节一致：records / total / page / size / pages。
 * 前端拦截器不做字段兜底，字段名与个数不可增删。
 */
@Schema(description = "统一分页对象：records / total / page / size / pages")
@Getter
public class PageResult<T> {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;

    @Schema(description = "当前页数据列表")
    private final List<T> records;

    @Schema(description = "符合条件的总记录数", example = "42")
    private final long total;

    @Schema(description = "当前页码，从 1 开始", example = "1")
    private final int page;

    @Schema(description = "每页条数，上限 100", example = "10")
    private final int size;

    @Schema(description = "总页数，由 total 与 size 算出", example = "5")
    private final int pages;

    private PageResult(List<T> records, long total, int page, int size, int pages) {
        this.records = records;
        this.total = total;
        this.page = page;
        this.size = size;
        this.pages = pages;
    }

    /**
     * 把 page/size 规整（page 小于 1 归 1，size 小于 1 归 10，超过 100 按 100）并算出总页数，
     * 规整只在这一处发生，Controller 与 Service 不再各自裁剪。
     */
    public static <T> PageResult<T> of(List<T> records, long total, int page, int size) {
        int safePage = safePage(page);
        int safeSize = safeSize(size);
        long safeTotal = Math.max(total, 0);
        int pages = (int) ((safeTotal + safeSize - 1) / safeSize);
        return new PageResult<>(records, safeTotal, safePage, safeSize, pages);
    }

    /**
     * 构造分页查询参数，与 {@link #of(List, long, int, int)} 用同一套规整规则。
     *
     * <p>必须走这里而不是直接 new Page：MyBatis-Plus 的 Page 在 size=0 时不返回任何行，
     * 若把请求里的 size=0 原样传给查询，就会出现「响应写 size=10、records 却是空」的错位。
     */
    public static <T> Page<T> toPage(int page, int size) {
        return new Page<>(safePage(page), safeSize(size));
    }

    private static int safePage(int page) {
        return page < DEFAULT_PAGE ? DEFAULT_PAGE : page;
    }

    private static int safeSize(int size) {
        return size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
    }

    public static <T> PageResult<T> empty(int page, int size) {
        return of(List.of(), 0, page, size);
    }

    /**
     * 直接由 MyBatis-Plus 的分页结果转换，省掉 Service 里重复的 getRecords()/getTotal() 取值。
     *
     * <p>页码与条数取分页插件回填的实际值，而不是请求里的原始值：插件会按 MAX_SIZE 截断 size，
     * 用请求值会让响应出现 size=9999、records 只有 100 条的矛盾。
     */
    public static <T> PageResult<T> of(IPage<T> page) {
        return of(page.getRecords(), page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    /**
     * 同上，顺带把实体逐条映射成 VO；mapper 通常是 {@code UserVO::of}。
     */
    public static <S, T> PageResult<T> of(IPage<S> page, Function<S, T> mapper) {
        List<T> records = page.getRecords().stream().map(mapper).toList();
        return of(records, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }
}
