package com.campus.event.module.event.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 智能体的活动检索条件（文档 14.5.1 的 searchEvents 参数）。
 *
 * <p>四个条件都以字符串接收：日期由模型把「这周六」转成 yyyy-MM-dd，
 * 服务端只校验格式与范围，不解析自然语言（文档 14.5.1 末尾）。
 */
@Data
@Schema(description = "智能体活动检索条件")
public class AgentEventQuery {

    @Schema(description = "关键词，模糊匹配活动标题", example = "讲座")
    private String keyword;

    /** LECTURE / CONTEST / SHOW / CLUB */
    @Schema(description = "活动分类，取值 LECTURE / CONTEST / SHOW / CLUB", example = "LECTURE")
    private String category;

    /** yyyy-MM-dd */
    @Schema(description = "开始日期（含当天），格式 yyyy-MM-dd", example = "2026-12-20")
    private String dateFrom;

    /** yyyy-MM-dd */
    @Schema(description = "结束日期（含当天），格式 yyyy-MM-dd", example = "2026-12-27")
    private String dateTo;

    /** 只返回还有余票的活动 */
    @Schema(description = "是否只返回还有余票的活动", example = "true")
    private Boolean onlyAvailable;
}
