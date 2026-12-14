package com.campus.event.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单明细实体，对应 order_item 表。
 * <p>
 * 一单一明细（{@code uk_item_order} 是唯一键，同时也当 order_id 的索引），
 * 数量恒为 1（{@code ck_item_quantity_one}）——这与 registration.quantity 的口径一致：
 * 一张票 = 一份报名 = 一个二维码，绝不允许「一单买两张」。
 * <p>
 * <b>ticket_name / unit_price 是成交快照</b>：票种后期改名或改价，历史订单仍显示当时的名字与价格。
 * 退款金额 = subtotal，必须按快照退，不能 join 回 ticket_type 取现价。
 */
@Data
@TableName("order_item")
public class OrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 一单一明细，uk_item_order 保证不会重复写 */
    private Long orderId;

    /** 票种 id（对应 ticket_type.id） */
    private Long ticketId;

    /** 成交时的票种名快照 */
    private String ticketName;

    /** 固定为 1，ck_item_quantity_one 兜底 */
    private Integer quantity;

    /** 成交单价快照 */
    private BigDecimal unitPrice;

    /** unit_price × quantity，落库存储而非计算列 */
    private BigDecimal subtotal;

    private LocalDateTime createdAt;
}
