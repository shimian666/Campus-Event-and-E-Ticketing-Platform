package com.campus.event.module.notice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 我的通知列表查询参数（GET /api/notices）。
 * <p>
 * page / size 不在这里做校验：文档 3.3 要求「page 小于 1 按 1 处理，size 超过 100 按 100 处理」，
 * 是**归一化**不是报错，所以放在 Service 里 clamp。
 */
@Data
@Schema(description = "我的通知列表查询参数")
public class NoticeQueryReq {

    @Schema(description = "通知类型，不传返回全部", example = "EVENT_REMINDER",
            allowableValues = {"REGISTER_SUCCESS", "EVENT_CHANGED", "EVENT_REMINDER", "REFUND"})
    private String type;

    @Schema(description = "已读标记：0 未读 / 1 已读，不传返回全部", example = "0")
    private Integer readFlag;

    @Schema(description = "页码，从 1 开始", example = "1", defaultValue = "1")
    private Integer page = 1;

    @Schema(description = "每页条数，上限 100", example = "10", defaultValue = "10")
    private Integer size = 10;
}
