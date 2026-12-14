package com.campus.event.module.notice.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 未读数量（文档 12.4 的 {@code data: { unread: 4 }}）。
 *
 * <p>用 record 而不是 @Data：只有一个字段、没有默认值，写成不可变值对象即可。
 */
@Schema(description = "未读通知数量")
public record UnreadCountVO(
        @Schema(description = "未读通知条数", example = "4")
        long unread
) {
}
