package com.campus.event.module.agent.vo;

import lombok.Data;

import java.util.List;

/**
 * 会话历史（文档 14.3 第 5 条）。
 */
@Data
public class AgentSessionHistoryVO {

    private String sessionId;

    private List<AgentMessageVO> messages;
}
