package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 会话历史（文档 14.3 第 5 条）。
 */
@Data
@Schema(description = "会话历史，含会话标识与全部消息")
public class AgentSessionHistoryVO {

    @Schema(description = "会话标识", example = "sess-20261220-0001")
    private String sessionId;

    @Schema(description = "该会话的全部消息，按时间升序")
    private List<AgentMessageVO> messages;
}
