package com.campus.event.module.notice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 我的通知查询条件（文档 12.4 的 {@code GET /api/notices}）。
 *
 * <p>type 与 readFlag 都可空，空表示不过滤；type 用字符串接收、在 Service 里解析，
 * 避免 {@code ?type=REGISTER_SUCCESS} 之外的大小写写法直接抛出类型转换异常。
 */
@Schema(description = "我的通知查询条件")
@Data
public class NoticeQuery {

    /** REGISTER_SUCCESS / EVENT_CHANGED / EVENT_REMINDER / REFUND，可空表示全部 */
    @Schema(description = "通知类型：REGISTER_SUCCESS / EVENT_CHANGED / EVENT_REMINDER / REFUND，可空表示全部",
            example = "REGISTER_SUCCESS")
    private String type;

    /** 0 未读 / 1 已读，可空表示全部 */
    @Schema(description = "阅读状态：0 未读 / 1 已读，可空表示全部", example = "0")
    private Integer readFlag;

    @Schema(description = "页码，小于 1 时按 1 处理", example = "1")
    private int page = 1;

    @Schema(description = "每页条数，上限 100", example = "10")
    private int size = 10;
}
