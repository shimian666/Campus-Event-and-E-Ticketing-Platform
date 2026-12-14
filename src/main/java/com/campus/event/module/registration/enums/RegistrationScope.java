package com.campus.event.module.registration.enums;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;

/**
 * 我的票夹的时间范围筛选（文档 9.4.3 的 scope 参数）。
 *
 * <p>用场次开始时间切分，而不是报名创建时间：用户关心的是「这场活动过去没有」。
 * 参数按文档用小写，因此解析时忽略大小写，非法值报 10001 而不是静默当成默认值。
 */
public enum RegistrationScope {

    /** 未开始（默认） */
    UPCOMING,

    /** 已结束 */
    PAST,

    /** 全部 */
    ALL;

    public static RegistrationScope parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return UPCOMING;
        }
        for (RegistrationScope scope : values()) {
            if (scope.name().equalsIgnoreCase(raw.trim())) {
                return scope;
            }
        }
        throw new BizException(ErrorCode.PARAM_INVALID, "scope 只能是 upcoming、past 或 all");
    }
}
