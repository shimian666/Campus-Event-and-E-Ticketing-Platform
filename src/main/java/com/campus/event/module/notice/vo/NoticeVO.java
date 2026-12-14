package com.campus.event.module.notice.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 通知列表项（文档 12.4）。
 * <p>
 * createdAt 按文档 3.7 返回 yyyy-MM-dd HH:mm:ss 字符串，不返回时间戳数字。
 */
@Data
@Schema(description = "通知列表项")
public class NoticeVO {

    @Schema(description = "通知 id", example = "901")
    private Long id;

    @Schema(description = "通知类型", example = "REGISTER_SUCCESS")
    private String type;

    @Schema(description = "标题", example = "报名成功")
    private String title;

    @Schema(description = "正文", example = "你已成功报名「人工智能前沿讲座」第一场 19:00，请提前 15 分钟入场。")
    private String content;

    @Schema(description = "关联活动 id，可空", example = "21")
    private Long eventId;

    @Schema(description = "0 未读 / 1 已读", example = "0")
    private Integer readFlag;

    @Schema(description = "创建时间", example = "2026-12-13 20:40:12")
    private String createdAt;
}
