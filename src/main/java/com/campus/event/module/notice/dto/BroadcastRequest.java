package com.campus.event.module.notice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 管理员广播入参（文档 12.3 第 5 条 {@code POST /api/admin/notices/broadcast}）。
 *
 * <p>长度上限与 schema.sql 的 notice.title / notice.content 一致，
 * 在接口边界就拦住超长文案，而不是等到落库时被数据库截断。
 */
@Schema(description = "管理员广播通知入参")
@Data
public class BroadcastRequest {

    @NotBlank(message = "通知标题不能为空")
    @Size(max = 200, message = "通知标题最长 200 个字符")
    @Schema(description = "通知标题，最长 200 个字符", example = "系统维护通知")
    private String title;

    @Size(max = 1000, message = "通知正文最长 1000 个字符")
    @Schema(description = "通知正文，最长 1000 个字符")
    private String content;

    /** 可空：与具体活动无关的广播不填 */
    @Schema(description = "关联活动 ID，可空；空表示与具体活动无关的广播", example = "1")
    private Long eventId;
}
