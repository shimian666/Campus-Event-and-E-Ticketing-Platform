package com.campus.event.module.stat.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 票种余量与售罄率（文档 13.6：售罄率 =（总库存 − 余量）/ 总库存 × 100，总库存为 0 时 "0.00"）。
 *
 * <p>soldCount 与 soldOutRate 是派生值，由 Service 补算；
 * type 与 status 的取舍见文档 8.2：「还有没有票」看 available_stock，status 仅供展示。
 */
@Data
public class StockVO {

    private Long ticketTypeId;

    private Long sessionId;

    private String name;

    /** FREE / PAID / REALNAME */
    private String type;

    private BigDecimal price;

    private int totalStock;

    private int availableStock;

    private int soldCount;

    /** 两位小数字符串，totalStock 为 0 时 "0.00" */
    private String soldOutRate;
}
