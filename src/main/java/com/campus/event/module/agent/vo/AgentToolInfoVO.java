package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 工具清单里的一项（文档 14.3 第 6 条、14.2 的「工具清单自省」）。
 *
 * <p>parameters 直接来自方法与 @ToolParam 生成的 JSON Schema，
 * 与模型看到的完全一致——调试时不必猜模型为什么没传某个参数。
 */
@Data
@Schema(description = "工具清单里的一项，含名称、说明与参数 Schema")
public class AgentToolInfoVO {

    @Schema(description = "工具名称", example = "checkTicketAvailability")
    private String name;

    @Schema(description = "工具功能说明", example = "查询场次与票种余量")
    private String description;

    @Schema(description = "参数的 JSON Schema，与模型看到的完全一致", example = "{\"type\":\"object\",\"properties\":{\"sessionId\":{\"type\":\"integer\"}}}")
    private String parameters;
}
