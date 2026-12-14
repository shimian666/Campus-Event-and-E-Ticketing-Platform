package com.campus.event.module.event.vo;

import lombok.Data;

import java.util.List;

/**
 * searchEvents 的返回体（文档 14.5.1）。
 *
 * <p>total 是命中总数而不是本次返回条数：条数被截到 10 条时，
 * total 会让模型知道「还有更多」，tip 里据此提示缩小范围。
 */
@Data
public class AgentEventSearchVO {

    private int total;

    private List<AgentEventVO> events;

    private String tip;
}
