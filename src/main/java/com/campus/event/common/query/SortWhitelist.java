package com.campus.event.common.query;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;

/**
 * sort 参数解析与白名单校验（文档 3.3、19.1 S9、TC-58）。
 *
 * <p>接受 {@code 字段名} 或 {@code 字段名,asc|desc}，字段名必须命中接口自己的白名单枚举，
 * 方向缺省 asc。解析失败一律抛 {@link ErrorCode#PARAM_INVALID}（10001）：
 * 静默忽略会让前端以为排序生效，而实际拿到的是默认顺序，排查成本更高。
 *
 * <p>调用方必须提供非空 fallback，这样「没传 sort」与「传了非法 sort」两条路径都是显式的，
 * 不存在 null 往下传的可能。
 */
public final class SortWhitelist {

    /** 合法取值最长不过「字段名,desc」，超长直接按非法处理，避免把整段 SQL 当字段名比一遍 */
    private static final int MAX_LENGTH = 64;

    private SortWhitelist() {
    }

    /**
     * @param sort      原始 sort 参数，可空
     * @param whitelist 该接口允许排序字段的枚举
     * @param fallback  sort 为空时使用的默认排序，不可为 null
     */
    public static <E extends Enum<E> & SortField> SortSpec parse(String sort, Class<E> whitelist, SortSpec fallback) {
        if (sort == null || sort.isBlank()) {
            return fallback;
        }

        String raw = sort.trim();
        if (raw.length() > MAX_LENGTH) {
            throw invalid();
        }

        String[] parts = raw.split(",", -1);
        if (parts.length > 2) {
            throw invalid();
        }

        String field = parts[0].trim();
        if (field.isEmpty()) {
            throw invalid();
        }

        boolean ascending = true;
        if (parts.length == 2) {
            ascending = parseDirection(parts[1].trim());
        }

        for (E candidate : whitelist.getEnumConstants()) {
            if (candidate.field().equals(field)) {
                return new SortSpec(candidate.column(), ascending);
            }
        }
        throw new BizException(ErrorCode.PARAM_INVALID, "不支持的排序字段：" + field);
    }

    private static boolean parseDirection(String direction) {
        if (direction.equalsIgnoreCase("asc")) {
            return true;
        }
        if (direction.equalsIgnoreCase("desc")) {
            return false;
        }
        throw new BizException(ErrorCode.PARAM_INVALID, "排序方向只能是 asc 或 desc");
    }

    private static BizException invalid() {
        return new BizException(ErrorCode.PARAM_INVALID, "sort 参数格式应为「字段名,asc|desc」");
    }
}
