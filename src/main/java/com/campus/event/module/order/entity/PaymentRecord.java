package com.campus.event.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.event.module.order.enums.PaymentStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * payment_record 映射，对应 schema.sql 的建表语句（文档 10.7）。
 *
 * <p>刻意不声明 active_order：它是 STORED 生成列，SUCCESS / REFUNDED 时取 order_id，
 * 配合 uk_pay_active_order 保证「一单最多一条成功流水」。
 * 退款改的是这条 SUCCESS 的 status，不能再插一条 REFUNDED——那会直接撞唯一键。
 */
@Data
@TableName("payment_record")
public class PaymentRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    /** 对外流水号，P + yyyyMMddHHmmss + 3 位秒内序号 */
    private String paymentNo;

    /** 回调幂等键，uk_pay_idem 挡住同一回调的重复投递 */
    private String idempotencyKey;

    private BigDecimal amount;

    /** 支付渠道，模拟支付固定 MOCK */
    private String channel;

    private PaymentStatus status;

    private String failReason;

    private LocalDateTime paidAt;

    private LocalDateTime createdAt;
}
