package com.campus.event.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * order_item 映射，一单一明细（uk_item_order）。
 *
 * <p>ticket_name 与 unit_price 是成交快照：票种后期改名改价，
 * 历史订单仍显示成交当时的信息，退款也按这里的单价计算（文档 10.4.1）。
 * quantity 恒为 1，由 ck_item_quantity_one 在库层保证。
 */
@Data
@TableName("order_item")
public class OrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    /** ticket_type.id，仅作追溯，退款金额不读它的现价 */
    private Long ticketId;

    /** 成交时的票种名称快照 */
    private String ticketName;

    private Integer quantity;

    /** 成交时的单价快照 */
    private BigDecimal unitPrice;

    /** unit_price × quantity，落库存储而非计算列 */
    private BigDecimal subtotal;

    private LocalDateTime createdAt;
}
