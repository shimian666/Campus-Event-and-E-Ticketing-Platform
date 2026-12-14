package com.campus.event.module.order.dto;

import lombok.Data;

/**
 * 我的订单查询条件（文档 10.3 第 2 条）。
 *
 * <p>status 以字符串接收、在 Service 里解析：传错值时给出明确提示，
 * 而不是让 Spring 抛一个「类型转换失败」的 10001 了事。
 */
@Data
public class OrderQuery {

    /** PENDING / PAID / CANCELLED / REFUNDED / EXPIRED，可空表示全部 */
    private String status;

    private int page = 1;

    private int size = 10;
}
