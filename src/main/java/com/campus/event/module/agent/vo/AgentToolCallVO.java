package com.campus.event.module.agent.vo;

import lombok.Data;

import java.util.Map;

/**
 * 一轮对话里的一次工具调用轨迹（文档 14.4.1 的 toolCalls 元素）。
 *
 * <p>三个状态：
 * SUCCESS——工具正常返回；
 * PENDING_CONFIRM——有副作用的工具只生成了摘要，未写库；
 * FAILED——工具抛了业务异常，error 里是错误码名。
 */
@Data
public class AgentToolCallVO {

    private String name;

    private Map<String, Object> arguments;

    private String status;

    /** 列表类工具的返回条数，其他工具为 null */
    private Integer resultCount;

    private long latencyMs;

    /** 失败时的错误码名，如 ALREADY_REGISTERED */
    private String error;
}
