package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * searchEvents 的返回体（文档 14.5.1）。
 *
 * <p>total 是命中总数而不是本次返回条数：条数被截到 10 条时，
 * total 会让模型知道「还有更多」，tip 里据此提示缩小范围。
 */
@Data
@Schema(description = "智能体活动检索结果")
public class AgentEventSearchVO {

    @Schema(description = "命中总数，不等于本次返回条数", example = "12")
    private int total;

    @Schema(description = "命中的活动列表，最多 10 条", example = "[1,2]")
    private List<AgentEventVO> events;

    @Schema(description = "给模型的提示语，结果被截断时说明还有更多", example = "共命中 12 场活动，仅返回前 10 场，可补充关键词或日期缩小范围")
    private String tip;
}
