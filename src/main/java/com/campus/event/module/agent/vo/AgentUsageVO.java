package com.campus.event.module.agent.vo;

import lombok.Data;

/**
 * 本轮模型调用的用量与耗时（文档 14.4.1 的 usage）。
 * 模型没有返回用量时（部分兼容端点）三个 token 字段为 null，latencyMs 始终有值。
 */
@Data
public class AgentUsageVO {

    private Integer promptTokens;

    private Integer completionTokens;

    private long latencyMs;
}
