package com.campus.event.module.notice.vo;

import com.campus.event.module.notice.enums.NoticeType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知列表项（文档 12.4 的 {@code records} 元素）。
 *
 * <p>字段与文档给出的 JSON 一一对应：id / type / title / content / eventId / readFlag / createdAt。
 * 不返回 user_id——列表接口只会取到本人的与广播的，返回接收人没有意义，
 * 反而会在广播的场合暴露「这条通知是给谁的」这个错误暗示。
 */
@Schema(description = "通知列表项")
@Data
public class NoticeVO {

    @Schema(description = "通知 ID", example = "1")
    private Long id;

    @Schema(description = "通知类型：REGISTER_SUCCESS / EVENT_CHANGED / EVENT_REMINDER / REFUND",
            example = "REGISTER_SUCCESS")
    private NoticeType type;

    @Schema(description = "通知标题", example = "报名成功")
    private String title;

    @Schema(description = "通知正文")
    private String content;

    @Schema(description = "关联活动 ID，广播通知为空", example = "1")
    private Long eventId;

    /** 0 未读 / 1 已读 */
    @Schema(description = "阅读状态：0 未读 / 1 已读", example = "0")
    private Integer readFlag;

    @Schema(description = "通知创建时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;
}
