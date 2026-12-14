package com.campus.event.module.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 我的订单查询条件（文档 10.3 第 2 条）。
 *
 * <p>status 以字符串接收、在 Service 里解析：传错值时给出明确提示，
 * 而不是让 Spring 抛一个「类型转换失败」的 10001 了事。
 */
@Data
@Schema(description = "我的订单查询条件")
public class OrderQuery {

    /** PENDING / PAID / CANCELLED / REFUNDED / EXPIRED，可空表示全部 */
    @Schema(description = "订单状态：PENDING / PAID / CANCELLED / REFUNDED / EXPIRED，为空表示全部", example = "PENDING")
    private String status;

    @Schema(description = "页码，从 1 开始", example = "1")
    private int page = 1;

    @Schema(description = "每页条数", example = "10")
    private int size = 10;
}
