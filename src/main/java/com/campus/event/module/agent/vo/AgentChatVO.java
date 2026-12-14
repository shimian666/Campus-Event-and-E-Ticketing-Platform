package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 对话响应（文档 14.4.1）。
 *
 * <p>answer 只由模型基于工具结果生成；toolCalls 是本轮真实发生的调用轨迹，
 * 用于演示「多步骤调用」与事后复盘；pendingAction 非空时前端必须渲染确认卡片。
 */
@Data
@Schema(description = "智能体对话响应，含回答、工具调用轨迹与待确认动作")
public class AgentChatVO {

    @Schema(description = "本轮会话标识，同一会话复用", example = "sess-20261220-0001")
    private String sessionId;

    @Schema(description = "模型基于工具结果生成的回答", example = "这场还有票，普通票余量 120 张。")
    private String answer;

    @Schema(description = "本轮真实发生的工具调用轨迹")
    private java.util.List<AgentToolCallVO> toolCalls;

    @Schema(description = "待确认动作，非空时前端必须渲染确认卡片")
    private PendingActionVO pendingAction;

    @Schema(description = "本轮模型调用的用量与耗时")
    private AgentUsageVO usage;
}
