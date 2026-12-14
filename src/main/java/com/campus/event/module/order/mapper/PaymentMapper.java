package com.campus.event.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.order.dto.PaymentRow;
import com.campus.event.module.order.entity.PaymentRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 支付流水读写（SQL 见 resources/mapper/order/PaymentMapper.xml）。
 * <p>
 * 幂等的两层防线在数据库（uk_pay_idem / uk_pay_active_order），本接口只负责发出语句
 * 并把「影响行数」如实返回——不要在这里 try-catch 吞掉 DuplicateKeyException，
 * 调用方需要靠它区分「重复投递」与「真冲突」。
 */
@Mapper
public interface PaymentMapper extends BaseMapper<PaymentRecord> {

    /** 某订单的全部流水，按创建时间正序（详情页按时间线展示） */
    List<PaymentRow> selectByOrderId(@Param("orderId") Long orderId);

    /**
     * 插流水（显式 XML 而不是 BaseMapper.insert）。
     * <p>
     * 同 {@code OrderMapper#insertOrder}：{@code active_order} 是生成列，显式列名保证它不出现在
     * INSERT 里；同时这条语句能被 H2 测试直接执行（唯一键冲突是幂等的核心，必须真跑一遍）。
     *
     * @return 影响行数；主键回填到 {@code record.id}
     */
    int insertPayment(PaymentRecord record);

    /** 按幂等键查流水：回调去重的第一层（uk_pay_idem 是第二层） */
    PaymentRow selectByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

    /** 按流水号查：真实网关的回调只带 paymentNo 时用得上，本项目回调两边都带 */
    PaymentRow selectByPaymentNo(@Param("paymentNo") String paymentNo);

    /**
     * 支付成功：只在 PENDING 上改。
     * <p>
     * 把 status 改成 SUCCESS 的瞬间，生成列 active_order 会变成 order_id，
     * 若该订单已有另一条 SUCCESS，这里会直接抛 DuplicateKeyException（uk_pay_active_order）——
     * 这正是「一单一成功」的数据库实现，不是异常，是设计。
     *
     * @return 1 = 本次确认成功；0 = 流水已不是 PENDING
     */
    int markSuccess(@Param("id") Long id, @Param("paidAt") LocalDateTime paidAt);

    /** 失败：只在 PENDING 上改，写 fail_reason；active_order 保持 NULL，允许后续重试 */
    int markFailed(@Param("id") Long id, @Param("failReason") String failReason);

    /**
     * 退款：把该订单的 SUCCESS 流水改成 REFUNDED。
     * <p>
     * <b>必须更新而不是新插一条</b>：active_order 在 SUCCESS 与 REFUNDED 两种状态下都取 order_id，
     * 新插一条 REFUNDED 会直接撞 uk_pay_active_order（文档 10.4.5 点名的坑）。
     *
     * @return 影响行数；0 表示没有可退的 SUCCESS 流水（调用方应回滚）
     */
    int markRefunded(@Param("orderId") Long orderId);

    /** 该订单是否已存在退款流水（退款重复校验用） */
    long countRefunded(@Param("orderId") Long orderId);
}
