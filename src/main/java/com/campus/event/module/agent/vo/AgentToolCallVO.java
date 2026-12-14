package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "一轮对话里的一次工具调用轨迹")
public class AgentToolCallVO {

    @Schema(description = "工具名称", example = "checkTicketAvailability")
    private String name;

    @Schema(description = "本次调用传入的参数键值对")
    private Map<String, Object> arguments;

    @Schema(description = "调用状态，取值 SUCCESS / PENDING_CONFIRM / FAILED", example = "SUCCESS")
    private String status;

    /** 列表类工具的返回条数，其他工具为 null */
    @Schema(description = "列表类工具的返回条数，其他工具为空", example = "120")
    private Integer resultCount;

    @Schema(description = "本次调用耗时，单位毫秒", example = "120")
    private long latencyMs;

    /** 失败时的错误码名，如 ALREADY_REGISTERED */
    @Schema(description = "失败时的错误码名", example = "ALREADY_REGISTERED")
    private String error;
}
