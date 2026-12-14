package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 场次下的票种摘要（文档 14.5.2 的 ticketTypes 元素）。
 *
 * <p>onSale 由服务端算好：状态在售、有余量、当前时间落在售卖窗口内三者同时成立。
 * 让模型自己判断「能不能买」会算错窗口，也会把已售罄的票推荐出去。
 */
@Data
@Schema(description = "智能体活动详情中的票种摘要")
public class AgentTicketBriefVO {

    @Schema(description = "票种 ID", example = "1")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "学生票")
    private String name;

    /** FREE / PAID / REALNAME */
    @Schema(description = "票种类型，取值 FREE / PAID / REALNAME", example = "PAID")
    private String type;

    @Schema(description = "票价", example = "120.00")
    private BigDecimal price;

    @Schema(description = "当前可售余量", example = "100")
    private Integer availableStock;

    @Schema(description = "当前是否可购买，由服务端综合状态、余量与售卖窗口算出", example = "true")
    private boolean onSale;

    /** 不可售时的唯一原因：已售罄 / 已下架 / 未开售 / 已停售；可售时为 null */
    @Schema(description = "不可售原因：已售罄 / 已下架 / 未开售 / 已停售，可售时为 null", example = "已售罄")
    private String reason;
}
