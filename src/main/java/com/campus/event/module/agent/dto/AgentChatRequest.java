package com.campus.event.module.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "智能体对话请求，含会话标识、用户消息与页面上下文")
public class AgentChatRequest {

    /** 前端生成的会话标识，同一会话复用，用于上下文与留痕 */
    @NotBlank(message = "sessionId 不能为空")
    @Size(max = 64, message = "sessionId 最长 64 个字符")
    @Schema(description = "前端生成的会话标识，同一会话复用，最长 64 个字符", example = "sess-20261220-0001")
    private String sessionId;

    @NotBlank(message = "message 不能为空")
    @Size(max = 500, message = "message 最长 500 个字符")
    @Schema(description = "用户发送的消息内容，最长 500 个字符", example = "这场还有票吗")
    private String message;

    @Schema(description = "页面上下文，如 {\"page\":\"EVENT_DETAIL\",\"eventId\":21}，用于理解指代")
    private Map<String, Object> context;
}
