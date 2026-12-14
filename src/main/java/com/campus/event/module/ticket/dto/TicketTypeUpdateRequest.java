package com.campus.event.module.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "修改票种入参，字段为 null 表示不修改")
public class TicketTypeUpdateRequest {

    @Size(max = 64, message = "票种名称最长 64 个字符")
    @Schema(description = "票种名称，同一场次内不可重名，最长 64 个字符", example = "学生早鸟票")
    private String name;

    @DecimalMin(value = "0.00", message = "票价不能为负数")
    @Digits(integer = 8, fraction = 2, message = "票价格式不正确，最多两位小数")
    @Schema(description = "票价，单位元，最多两位小数", example = "99.00")
    private BigDecimal price;

    @Schema(description = "开售时间", example = "2026-12-01 00:00:00")
    private LocalDateTime saleStart;

    @Schema(description = "停售时间，需晚于开售时间", example = "2026-12-20 18:00:00")
    private LocalDateTime saleEnd;

    /** 1 可退 / 0 不可退 */
    @Schema(description = "是否可退，1 表示可退、0 表示不可退", example = "1")
    private Integer refundable;
}
