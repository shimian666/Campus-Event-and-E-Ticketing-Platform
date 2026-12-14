package com.campus.event.module.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 重复下单时随 60002 下发的数据（文档 10.4.1）。
 * <p>
 * 前端必须拿到这两个值：{@code orderId} 用于跳转「继续支付」，
 * {@code expireTime} 用于显示还剩几分钟。缺了它们，用户只会看到一句
 * 「你有一笔待支付订单」，却没有任何入口去处理它。
 */
@Data
@Schema(description = "已有进行中订单的提示数据")
public class OrderConflictVO {

    @Schema(description = "进行中的订单 id", example = "76")
    private Long orderId;

    @Schema(description = "该订单的支付截止时间", example = "2026-12-13 20:58:00")
    private String expireTime;
}
