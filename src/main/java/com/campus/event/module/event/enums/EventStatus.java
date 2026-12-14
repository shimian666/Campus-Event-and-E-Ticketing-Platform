package com.campus.event.module.event.enums;

/**
 * 活动状态机（文档 6.1 / 15.1）：
 *
 * <pre>
 * DRAFT ──发布──▶ PUBLISHED ──结束──▶ FINISHED
 *   │                │
 *   │删除            └──取消──▶ CANCELLED
 *   ▼
 *  deleted = 1（逻辑删除）
 * </pre>
 *
 * <p>FINISHED 与 CANCELLED 都是终态，不可再编辑、也不可再发布（文档 6.4.4）。
 * 取消不可逆：已报名用户会收到通知，库存与名额回滚，付费订单退款。
 */
public enum EventStatus {

    /** 草稿：只有组织者本人与管理员可见 */
    DRAFT,

    /** 已发布：对外可见，下属场次与票种才允许被报名 */
    PUBLISHED,

    /** 已结束 */
    FINISHED,

    /** 已取消 */
    CANCELLED
}
