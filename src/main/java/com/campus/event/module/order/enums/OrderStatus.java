package com.campus.event.module.order.enums;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;

/**
 * 订单状态（文档 16.5 状态机）。
 * <p>
 * <pre>
 *               ┌──► CANCELLED （用户/管理员取消，回补库存与名额）
 * PENDING ──────┼──► EXPIRED    （定时任务：expire_time &lt; NOW()，回补库存与名额）
 *               └──► PAID ─────► REFUNDED （退款，报名同退、流水改 REFUNDED、回补）
 * </pre>
 * PAID / CANCELLED / EXPIRED / REFUNDED 都是终态，任何终态都不能回到 PENDING。
 * 状态变更一律「条件更新 + 判断影响行数」，不先查后改（文档 16.7）。
 */
public enum OrderStatus {

    /** 待支付：已占库存与名额，expire_time 到点后由定时任务关单 */
    PENDING,
    /** 已支付：已签发电子票，ticket_order.registration_id 已回填 */
    PAID,
    /** 已取消：用户主动取消或管理员关单，库存与名额已回补 */
    CANCELLED,
    /** 已退款：付费票的终态之一，原 SUCCESS 流水被改成 REFUNDED（不新插一条） */
    REFUNDED,
    /** 超时关闭：定时任务关单，与 CANCELLED 的区别只在「谁触发的」，用于报表区分 */
    EXPIRED;

    /** 是否终态（不可再流转） */
    public boolean isFinal() {
        return this != PENDING;
    }

    /** 是否占用「用户 + 场次」的唯一位（对应生成列 active_session 的口径） */
    public boolean occupiesSession() {
        return this == PENDING || this == PAID;
    }

    /**
     * 严格解析：非法值抛 10001，不猜。
     * 用于「我的订单」的 status 筛选参数。
     */
    public static OrderStatus fromCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        try {
            return valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "订单状态只能是 PENDING / PAID / CANCELLED / REFUNDED / EXPIRED");
        }
    }
}
