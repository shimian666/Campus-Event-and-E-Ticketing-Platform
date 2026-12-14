package com.campus.event.module.event.dto;

import lombok.Data;

/**
 * 智能体的活动检索条件（文档 14.5.1 的 searchEvents 参数）。
 *
 * <p>四个条件都以字符串接收：日期由模型把「这周六」转成 yyyy-MM-dd，
 * 服务端只校验格式与范围，不解析自然语言（文档 14.5.1 末尾）。
 */
@Data
public class AgentEventQuery {

    private String keyword;

    /** LECTURE / CONTEST / SHOW / CLUB */
    private String category;

    /** yyyy-MM-dd */
    private String dateFrom;

    /** yyyy-MM-dd */
    private String dateTo;

    /** 只返回还有余票的活动 */
    private Boolean onlyAvailable;
}
