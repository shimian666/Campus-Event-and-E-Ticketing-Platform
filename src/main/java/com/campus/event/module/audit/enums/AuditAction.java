package com.campus.event.module.audit.enums;

/**
 * 审计动作标识，命名规则「模块_动作」，取值对齐需求文档附录 C。
 *
 * <p>用枚举而不是散落的字符串常量：M10 的审计查询按 action 过滤，
 * 前端下拉框也从这里取值，拼错的字符串不会变成查不到的空结果。
 */
public enum AuditAction {

    USER_LOGIN,
    USER_LOGOUT,
    USER_STATUS_CHANGE,

    EVENT_PUBLISH,
    EVENT_CANCEL,

    TICKET_STOCK_ADJUST,
    TICKET_REFUND,

    ORDER_PAID,

    CHECKIN_MANUAL
}
