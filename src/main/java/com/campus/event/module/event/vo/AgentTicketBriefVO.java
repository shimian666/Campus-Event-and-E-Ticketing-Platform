package com.campus.event.module.event.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 场次下的票种摘要（文档 14.5.2 的 ticketTypes 元素）。
 *
 * <p>onSale 由服务端算好：状态在售、有余量、当前时间落在售卖窗口内三者同时成立。
 * 让模型自己判断「能不能买」会算错窗口，也会把已售罄的票推荐出去。
 */
@Data
public class AgentTicketBriefVO {

    private Long ticketTypeId;

    private String name;

    /** FREE / PAID / REALNAME */
    private String type;

    private BigDecimal price;

    private Integer availableStock;

    private boolean onSale;

    /** 不可售时的唯一原因：已售罄 / 已下架 / 未开售 / 已停售；可售时为 null */
    private String reason;
}
