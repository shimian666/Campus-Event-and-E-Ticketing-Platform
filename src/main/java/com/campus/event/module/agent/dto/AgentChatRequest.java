package com.campus.event.module.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Map;

/**
 * 对话请求（文档 14.4.1）。
 *
 * <p>context 是页面上下文，例如 {@code {"page":"EVENT_DETAIL","eventId":21}}，
 * 用来理解「这场还有票吗」里的指代；服务端把它拼进系统提示词，不做业务判断。
 */
@Data
public class AgentChatRequest {

    /** 前端生成的会话标识，同一会话复用，用于上下文与留痕 */
    @NotBlank(message = "sessionId 不能为空")
    @Size(max = 64, message = "sessionId 最长 64 个字符")
    private String sessionId;

    @NotBlank(message = "message 不能为空")
    @Size(max = 500, message = "message 最长 500 个字符")
    private String message;

    private Map<String, Object> context;
}
