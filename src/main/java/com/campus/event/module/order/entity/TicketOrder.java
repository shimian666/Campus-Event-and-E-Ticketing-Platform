package com.campus.event.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.event.module.order.enums.OrderStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ticket_order 映射，对应 schema.sql 的建表语句（文档 10.7）。
 *
 * <p>三个必须注意的点：
 * <ul>
 *   <li>刻意不声明 active_session：它是 STORED 生成列，
 *       PENDING / PAID 时取 session_id，结束后变 NULL，用来放开「重新下单」；</li>
 *   <li>registration_id 支付成功后才回填，uk_order_registration 保证一报名一订单；</li>
 *   <li>金额只在下单时写一次，之后退款按 amount 原路退，不按票种现价重算。</li>
 * </ul>
 */
@Data
@TableName("ticket_order")
public class TicketOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 对外单号，O + yyyyMMddHHmm + 4 位分钟序号 */
    private String orderNo;

    private Long userId;

    private Long eventId;

    private Long sessionId;

    /** 支付成功后回填的报名 id，未支付为 null */
    private Long registrationId;

    /** 订单金额，等于明细 subtotal */
    private BigDecimal amount;

    private OrderStatus status;

    /** 支付渠道，模拟支付固定 MOCK */
    private String payChannel;

    private LocalDateTime payTime;

    /** 超时关单时间：下单时间 + ORDER_EXPIRE_MINUTES */
    private LocalDateTime expireTime;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
