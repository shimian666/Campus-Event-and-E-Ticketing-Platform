package com.campus.event.module.event.enums;

/**
 * 活动分类，落库 event_info.category（VARCHAR(24)，按 name() 存）。
 *
 * <p>四类与文档 2.5 / 6.6 一致，不建字典表：分类是产品口径，不会由用户维护。
 */
public enum EventCategory {

    /** 讲座 */
    LECTURE,

    /** 竞赛 */
    CONTEST,

    /** 演出 */
    SHOW,

    /** 社团活动 */
    CLUB
}
