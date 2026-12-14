package com.campus.event.module.session.enums;

/**
 * 场次状态机（文档 7.4.4、15.1）：
 *
 * <pre>
 * OPEN ──关闭──▶ CLOSED
 *   ▲               │
 *   └────恢复───────┘
 *   │               │
 *   └────结束───────┴──▶ FINISHED
 * </pre>
 *
 * <p>三条口径：
 * <ul>
 *   <li>OPEN ⇄ CLOSED 由组织者通过 PATCH /api/sessions/{id}/status 切换，只影响新报名，
 *       已报名的人仍然可以签到入场，不能被渲染成「活动取消」；</li>
 *   <li>FINISHED 只能由活动结束（M3 的 finish 级联）或 EventFinishTask 置位，
 *       接口不接受手工设置，置位后不可再打开；</li>
 *   <li>报名接口（M6）只认 OPEN，判断在扣名额的 SQL 条件里，不只看本枚举。</li>
 * </ul>
 */
public enum SessionStatus {

    /** 开放：可以接受新报名 */
    OPEN,

    /** 关闭：拒绝新报名，已报名不受影响 */
    CLOSED,

    /** 已结束：终态，仅由活动结束或定时任务置位 */
    FINISHED
}
