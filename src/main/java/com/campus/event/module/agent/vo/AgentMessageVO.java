package com.campus.event.module.agent.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话历史里的一条消息（文档 14.3 第 5 条）。
 * role 取 USER / ASSISTANT，前端按聊天记录渲染，刷新页面后可继续。
 */
@Data
public class AgentMessageVO {

    private String role;

    private String content;

    /** 仅助手消息有值：本轮工具轨迹的原始记录，便于复盘 */
    private String toolCalls;

    private LocalDateTime createdAt;

    public static AgentMessageVO of(String role, String content, String toolCalls, LocalDateTime createdAt) {
        AgentMessageVO vo = new AgentMessageVO();
        vo.setRole(role);
        vo.setContent(content);
        vo.setToolCalls(toolCalls);
        vo.setCreatedAt(createdAt);
        return vo;
    }
}
