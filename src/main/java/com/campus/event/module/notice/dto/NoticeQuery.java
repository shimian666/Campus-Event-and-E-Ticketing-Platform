package com.campus.event.module.notice.dto;

import lombok.Data;

/**
 * 我的通知查询条件（文档 12.4 的 {@code GET /api/notices}）。
 *
 * <p>type 与 readFlag 都可空，空表示不过滤；type 用字符串接收、在 Service 里解析，
 * 避免 {@code ?type=REGISTER_SUCCESS} 之外的大小写写法直接抛出类型转换异常。
 */
@Data
public class NoticeQuery {

    /** REGISTER_SUCCESS / EVENT_CHANGED / EVENT_REMINDER / REFUND，可空表示全部 */
    private String type;

    /** 0 未读 / 1 已读，可空表示全部 */
    private Integer readFlag;

    private int page = 1;

    private int size = 10;
}
