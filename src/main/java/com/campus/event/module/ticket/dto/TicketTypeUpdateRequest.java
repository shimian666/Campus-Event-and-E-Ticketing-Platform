package com.campus.event.module.ticket.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 修改票种入参（文档 8.4.2 的 PUT /api/ticket-types/{id}）。
 *
 * <p>只允许改名称、价格、售卖窗口与可退标记：类型与库存都不在这里——
 * 类型决定报名入口，改了等于换一种票；库存只能走 /stock，那条路径要留审计。
 *
 * <p>字段全部可空，null 表示「这次不改」。
 */
@Data
public class TicketTypeUpdateRequest {

    @Size(max = 64, message = "票种名称最长 64 个字符")
    private String name;

    @DecimalMin(value = "0.00", message = "票价不能为负数")
    @Digits(integer = 8, fraction = 2, message = "票价格式不正确，最多两位小数")
    private BigDecimal price;

    private LocalDateTime saleStart;

    private LocalDateTime saleEnd;

    /** 1 可退 / 0 不可退 */
    private Integer refundable;
}
