package com.campus.event.module.notice.enums;

/**
 * 通知类型，对应 schema.sql 的 {@code notice.type}。
 *
 * <p>取值与建表注释一致：REGISTER_SUCCESS / EVENT_CHANGED / EVENT_REMINDER / REFUND。
 * M6 只用到前两个，其余留给 M7、M8 与定时提醒任务，先定义好避免各处写字符串。
 */
public enum NoticeType {

    /** 报名成功 */
    REGISTER_SUCCESS,

    /** 活动变更、取消报名、活动取消 */
    EVENT_CHANGED,

    /** 开场提醒（定时任务写） */
    EVENT_REMINDER,

    /** 退款完成 */
    REFUND
}
