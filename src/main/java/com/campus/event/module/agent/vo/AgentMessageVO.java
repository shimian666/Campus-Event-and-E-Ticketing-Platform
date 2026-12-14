package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话历史里的一条消息（文档 14.3 第 5 条）。
 * role 取 USER / ASSISTANT，前端按聊天记录渲染，刷新页面后可继续。
 */
@Data
@Schema(description = "会话历史里的一条消息")
public class AgentMessageVO {

    @Schema(description = "消息角色，取值 USER / ASSISTANT", example = "USER")
    private String role;

    @Schema(description = "消息内容", example = "这场还有票吗")
    private String content;

    /** 仅助手消息有值：本轮工具轨迹的原始记录，便于复盘 */
    @Schema(description = "本轮工具轨迹的原始记录，仅助手消息有值")
    private String toolCalls;

    @Schema(description = "消息创建时间", example = "2026-12-20 19:00:00")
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
