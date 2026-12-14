package com.campus.event.module.event.vo;

import com.campus.event.module.event.enums.EventStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 创建活动的出参（文档 6.4.3 的 {@code data: { id, status }}）。
 *
 * <p>status 永远是 DRAFT，仍显式返回：前端据此直接渲染草稿页，不用猜。
 */
@Schema(description = "创建活动返回结果")
public record EventCreatedVO(
        @Schema(description = "活动 ID", example = "1")
        Long id,
        @Schema(description = "活动状态，创建后固定为 DRAFT", example = "DRAFT")
        EventStatus status) {
}
