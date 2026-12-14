package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 本轮模型调用的用量与耗时（文档 14.4.1 的 usage）。
 * 模型没有返回用量时（部分兼容端点）三个 token 字段为 null，latencyMs 始终有值。
 */
@Data
@Schema(description = "本轮模型调用的用量与耗时")
public class AgentUsageVO {

    @Schema(description = "提示词 token 数，模型未返回时为空", example = "120")
    private Integer promptTokens;

    @Schema(description = "生成内容 token 数，模型未返回时为空", example = "120")
    private Integer completionTokens;

    @Schema(description = "本轮调用耗时，单位毫秒，始终有值", example = "120")
    private long latencyMs;
}
