package com.campus.event.module.order.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付流水实体，对应 payment_record 表（文档 10.7 / 16.6）。
 * <p>
 * 幂等靠两个唯一键，缺一不可：
 * <ul>
 *   <li>{@code uk_pay_idem (idempotency_key)}：挡住同一个回调的重复投递；</li>
 *   <li>{@code uk_pay_active_order (active_order)}：{@code active_order} 生成列在 SUCCESS / REFUNDED 时
 *       取 order_id，挡住「不同幂等键、同一订单的第二条成功流水」（前端连点支付、网关重复通知）。</li>
 * </ul>
 * 两层都命中时**返回成功并置 duplicated=true**，不能报错——支付回调报错会让网关无限重试。
 */
@Data
@TableName("payment_record")
public class PaymentRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    /** 流水号：P + yyyyMMddHHmmss + 3 位序号（uk_pay_no）；同一订单可有多个（失败重试） */
    private String paymentNo;

    /** 回调幂等键（uk_pay_idem），必填 */
    private String idempotencyKey;

    private BigDecimal amount;

    /** 渠道：本项目只有 MOCK */
    private String channel;

    /** PENDING / SUCCESS / FAILED / REFUNDED */
    private String status;

    private String failReason;

    private LocalDateTime paidAt;

    private LocalDateTime createdAt;

    /** 生成列，数据库算，不参与写 */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Long activeOrder;
}
