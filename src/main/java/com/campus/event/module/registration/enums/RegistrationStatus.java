package com.campus.event.module.registration.enums;

/**
 * 报名状态，对应 schema.sql 的 {@code registration.status} 与文档 16.4 的状态机。
 *
 * <p>REGISTERED 与 CHECKED_IN 是「有效报名」——生成列 active_session 只在这两个状态下
 * 取 session_id，因此也只有它们占用 (user_id, session_id) 的唯一约束。
 */
public enum RegistrationStatus {

    /** 已报名，未入场 */
    REGISTERED,

    /** 已签到入场 */
    CHECKED_IN,

    /** 已取消（用户主动取消或活动取消），名额与库存已回补 */
    CANCELLED,

    /** 已退票（付费票退款后） */
    REFUNDED
}
