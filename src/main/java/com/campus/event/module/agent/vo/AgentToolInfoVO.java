package com.campus.event.module.agent.vo;

import lombok.Data;

/**
 * 工具清单里的一项（文档 14.3 第 6 条、14.2 的「工具清单自省」）。
 *
 * <p>parameters 直接来自方法与 @ToolParam 生成的 JSON Schema，
 * 与模型看到的完全一致——调试时不必猜模型为什么没传某个参数。
 */
@Data
public class AgentToolInfoVO {

    private String name;

    private String description;

    private String parameters;
}
