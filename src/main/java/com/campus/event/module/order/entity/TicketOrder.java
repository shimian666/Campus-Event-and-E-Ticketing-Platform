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
 * 订单实体，对应 ticket_order 表（sql/schema.sql，文档 10.7）。
 * <p>
 * 三条列级约束必须知道：
 * <ol>
 *   <li>{@code active_session} 是 STORED 生成列：PENDING / PAID 时取 session_id，
 *       结束时变 NULL；配合 {@code uk_order_user_active_session (user_id, active_session)}
 *       实现「同一用户同一场次只能有一笔进行中的订单」+「取消后可以重新下单」。
 *       <b>绝不能出现在 INSERT / UPDATE 里</b>，MySQL 会直接报 generated column 错误；</li>
 *   <li>{@code registration_id} 支付成功后才回填，{@code uk_order_registration} 保证
 *       「一报名一订单」，多个 NULL 合法（多笔未支付订单并存）；</li>
 *   <li>{@code amount} 是<b>成交金额</b>，退款按它退，不按 ticket_type.price 退。
 *       票种改价后历史订单必须仍显示当时的价格。</li>
 * </ol>
 */
@Data
@TableName("ticket_order")
public class TicketOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 对外订单号：O + yyyyMMddHHmm + 4 位序号（uk_order_no），不暴露自增 id */
    private String orderNo;

    private Long userId;

    private Long eventId;

    /** 下单场次，防重复下单的判定依据（生成列 active_session 取的就是它） */
    private Long sessionId;

    /** 支付成功后回填，未支付为 NULL */
    private Long registrationId;

    private BigDecimal amount;

    /** PENDING / PAID / CANCELLED / REFUNDED / EXPIRED */
    private String status;

    /** 支付渠道，模拟支付固定 MOCK */
    private String payChannel;

    private LocalDateTime payTime;

    /** 超时关单依据：下单时写 NOW() + order.expire-minutes（默认 15 分钟） */
    private LocalDateTime expireTime;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;

    /**
     * STORED 生成列，由数据库计算，**不参与任何写操作**。
     * 写成 {@code NEVER} 是为了防止哪天有人用 MyBatis-Plus 的 updateById 带出这一列。
     */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Long activeSession;
}
