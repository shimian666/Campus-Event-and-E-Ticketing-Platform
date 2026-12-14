package com.campus.event.module.agent.vo;

import lombok.Data;

/**
 * 对话响应（文档 14.4.1）。
 *
 * <p>answer 只由模型基于工具结果生成；toolCalls 是本轮真实发生的调用轨迹，
 * 用于演示「多步骤调用」与事后复盘；pendingAction 非空时前端必须渲染确认卡片。
 */
@Data
public class AgentChatVO {

    private String sessionId;

    private String answer;

    private java.util.List<AgentToolCallVO> toolCalls;

    private PendingActionVO pendingAction;

    private AgentUsageVO usage;
}
