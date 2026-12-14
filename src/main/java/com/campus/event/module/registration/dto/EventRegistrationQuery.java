package com.campus.event.module.registration.dto;

import lombok.Data;

/**
 * 活动报名名单查询条件（文档 9.4.7 的 GET /api/events/{eventId}/registrations）。
 *
 * <p>keyword 同时匹配报名单号、票码与姓名；姓名匹配要用到 sys_user 的 JOIN，
 * 因此拼在一条 SQL 里，而不是先查 id 列表再二次查询。
 */
@Data
public class EventRegistrationQuery {

    /** 按场次筛选，可空表示整个活动 */
    private Long sessionId;

    /** REGISTERED / CHECKED_IN / CANCELLED / REFUNDED，可空表示全部 */
    private String status;

    /** 报名单号 / 票码 / 姓名 模糊匹配，可空 */
    private String keyword;

    private int page = 1;

    private int size = 10;
}
