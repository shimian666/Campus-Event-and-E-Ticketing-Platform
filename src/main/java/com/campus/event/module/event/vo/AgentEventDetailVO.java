package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * getEventDetails 的返回体（文档 14.5.2）。
 *
 * <p>found=false 是正常返回而不是异常：活动不存在或未发布时，
 * 由工具把 { found:false, reason } 交给模型，要求它据实回答「没有找到」。
 */
@Data
@Schema(description = "智能体活动详情返回体")
public class AgentEventDetailVO {

    @Schema(description = "是否找到活动；false 为正常返回而非异常", example = "true")
    private boolean found;

    @Schema(description = "未找到时的原因说明，found 为 true 时为 null", example = "活动不存在或未发布")
    private String reason;

    @Schema(description = "活动 ID", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园人工智能讲座")
    private String title;

    @Schema(description = "活动分类，取值 LECTURE / CONTEST / SHOW / CLUB", example = "LECTURE")
    private String category;

    @Schema(description = "场地名称", example = "图书馆报告厅")
    private String venueName;

    @Schema(description = "活动简介", example = "邀请业界专家分享大模型在校园场景的落地实践")
    private String summary;

    /** 参与须知，模型回答「几点入场」「能不能退」时引用这一条 */
    @Schema(description = "参与须知，回答入场与退票规则时引用", example = "请提前 15 分钟入场，凭学生证签到。")
    private String notice;

    @Schema(description = "活动状态，取值 DRAFT / PUBLISHED / FINISHED / CANCELLED", example = "PUBLISHED")
    private String status;

    @Schema(description = "该活动下仍开放的场次列表", example = "[1,2]")
    private List<AgentEventDetailSessionVO> sessions;
}
