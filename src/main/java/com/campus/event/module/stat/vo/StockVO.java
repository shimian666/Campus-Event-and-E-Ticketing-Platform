package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 票种余量与售罄率（文档 13.6：售罄率 =（总库存 − 余量）/ 总库存 × 100，总库存为 0 时 "0.00"）。
 *
 * <p>soldCount 与 soldOutRate 是派生值，由 Service 补算；
 * type 与 status 的取舍见文档 8.2：「还有没有票」看 available_stock，status 仅供展示。
 */
@Data
@Schema(description = "票种余量与售罄率")
public class StockVO {

    @Schema(description = "票种 ID", example = "1")
    private Long ticketTypeId;

    @Schema(description = "所属场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "票种名称", example = "普通票")
    private String name;

    /** FREE / PAID / REALNAME */
    @Schema(description = "票种类型，取值 FREE / PAID / REALNAME", example = "PAID")
    private String type;

    @Schema(description = "票价，两位小数字符串", example = "120.00")
    private BigDecimal price;

    @Schema(description = "总库存", example = "120")
    private int totalStock;

    @Schema(description = "剩余可用库存，判断是否还有票看此值", example = "120")
    private int availableStock;

    @Schema(description = "已售数量，即总库存减余量", example = "120")
    private int soldCount;

    /** 两位小数字符串，totalStock 为 0 时 "0.00" */
    @Schema(description = "售罄率，两位小数字符串，总库存为 0 时为 0.00", example = "85.50")
    private String soldOutRate;
}
