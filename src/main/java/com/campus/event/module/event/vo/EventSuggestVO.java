package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 搜索框联想词（文档 6.4.7 的 GET /api/events/suggest）。
 */
@Data
@Schema(description = "搜索框联想词")
public class EventSuggestVO {

    @Schema(description = "活动 ID", example = "1")
    private Long id;

    @Schema(description = "活动标题", example = "校园人工智能讲座")
    private String title;
}
