package com.campus.event.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.order.entity.PaymentRecord;
import com.campus.event.module.order.vo.PaymentVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * payment_record 的读写入口。
 *
 * <p>退款不是插一条新流水，而是把原 SUCCESS 改成 REFUNDED（文档 10.4.5）：
 * active_order 生成列在两种状态下都占位，新插一条会直接撞 uk_pay_active_order。
 */
@Mapper
public interface PaymentRecordMapper extends BaseMapper<PaymentRecord> {

    /** 回调幂等预检：同一幂等键已投递过则直接返回重复。 */
    PaymentRecord selectByIdempotencyKey(@Param("key") String key);

    /** 当前秒内已存在的流水条数，只作 payment_no 序号的种子。 */
    long countBySecond(@Param("second") LocalDateTime second);

    /** 订单的流水列表，按时间正序（失败重试会有多条）。 */
    List<PaymentVO> selectByOrderId(@Param("orderId") Long orderId);

    /** 把该订单的 SUCCESS 流水改为 REFUNDED，影响 0 行说明没有可退的成功流水。 */
    int markRefundedByOrder(@Param("orderId") Long orderId);

    /** 该订单已退款的流水条数，用于拦住重复退款。 */
    long countRefunded(@Param("orderId") Long orderId);

    /** 该订单的成功流水（SUCCESS / REFUNDED），用于支付前的重复支付预检。 */
    PaymentRecord selectActiveByOrder(@Param("orderId") Long orderId);
}
