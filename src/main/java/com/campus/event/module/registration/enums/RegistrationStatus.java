package com.campus.event.module.registration.enums;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;

/**
 * 报名状态（文档 9.8 / 16 状态机总表）。
 * <p>
 * 与 registration.status 列上的枚举值一一对应，改这里必须同步改数据库注释与文档。
 * 状态流转只允许：REGISTERED → CHECKED_IN（签到）/ REGISTERED → CANCELLED（取消）/
 * REGISTERED → REFUNDED（付费票退款）。已签到不可取消（50003）。
 */
public enum RegistrationStatus {

    /** 已报名，未入场 */
    REGISTERED,
    /** 已签到，电子票作废 */
    CHECKED_IN,
    /** 已取消（用户主动取消，名额与库存已回补） */
    CANCELLED,
    /** 已退票（付费票退款到账） */
    REFUNDED;

    /**
     * 严格解析：非法值抛 10001，不做「猜一个最像的」兜底。
     * 用于入参筛选（如票夹的 status 参数）。
     */
    public static RegistrationStatus fromCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        try {
            return valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "报名状态只能是 REGISTERED / CHECKED_IN / CANCELLED / REFUNDED");
        }
    }

    /** 有效报名（占用名额、票码可用） */
    public boolean isActive() {
        return this == REGISTERED || this == CHECKED_IN;
    }
}
