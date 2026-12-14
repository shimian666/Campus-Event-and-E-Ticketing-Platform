package com.campus.event.module.notice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 发布广播通知（POST /api/admin/notices/broadcast，ADMIN）。
 * <p>
 * 广播 = 插入一条 user_id 为 NULL 的 notice，所有用户都能查到。
 */
@Data
@Schema(description = "广播通知请求")
public class BroadcastNoticeReq {

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题不能超过 200 个字符")
    @Schema(description = "标题", example = "系统维护通知", requiredMode = Schema.RequiredMode.REQUIRED)
    private String title;

    @NotBlank(message = "正文不能为空")
    @Size(max = 1000, message = "正文不能超过 1000 个字符")
    @Schema(description = "正文", example = "平台将于今晚 23:00 至 24:00 维护，期间暂停报名。",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String content;

    @Schema(description = "关联活动 id，可空；不传表示与具体活动无关", example = "21")
    private Long eventId;

    /**
     * 文档四种类型里没有"系统公告"，广播沿用 EVENT_CHANGED 并在文案里写清原因；
     * 如后续要独立的 SYSTEM 类型，需先改文档附录 C，不允许代码里偷偷加一个枚举值。
     */
    @Schema(description = "通知类型，默认 EVENT_CHANGED", example = "EVENT_CHANGED",
            allowableValues = {"REGISTER_SUCCESS", "EVENT_CHANGED", "EVENT_REMINDER", "REFUND"})
    private String type;
}
