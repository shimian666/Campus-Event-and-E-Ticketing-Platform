package com.campus.event.module.checkin.dto;

import lombok.Data;

/**
 * 核验记录查询条件（文档 11.3 第 2 条）。
 *
 * <p>三个过滤条件都可空：核验员按现场需要看某一场的全部扫码，
 * 组织者按活动看，管理员看全平台。
 */
@Data
public class CheckinRecordQuery {

    /** 按活动筛选，可空 */
    private Long eventId;

    /** 按场次筛选，可空 */
    private Long sessionId;

    /** SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION，可空表示全部 */
    private String result;

    private int page = 1;

    private int size = 10;
}
