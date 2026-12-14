package com.campus.event.module.order.service;

import com.campus.event.module.order.dto.PayRequest;
import com.campus.event.module.order.dto.PaymentCallbackRequest;
import com.campus.event.module.order.vo.CallbackResultVO;
import com.campus.event.module.order.vo.PayResultVO;

/**
 * M7 支付服务，对应需求文档 10.4.2 与 10.4.3。
 *
 * <p>契约：
 * <ul>
 *   <li>{@link #pay} 是「发起支付 + 确认成功」的合并形态，供前端一键模拟支付；</li>
 *   <li>{@link #callback} 保留独立回调入口，用幂等键演示网关重复通知；
 *       重复投递一律返回成功 + duplicated=true，绝不报错——报错会让网关无限重试；</li>
 *   <li>报名由 M6 的 {@code createForPaidOrder} 生成，本服务不再扣库存；</li>
 *   <li>流水与订单的写入在同一个事务里，不会出现「扣了钱却没有票」。</li>
 * </ul>
 */
public interface PaymentService {

    /**
     * 模拟支付（文档 10.4.2）：校验归属与状态 → 校验金额 → 写成功流水 → 生成报名 → 回填订单 → 写审计。
     *
     * @throws com.campus.event.common.exception.BizException
     *         60001/60002/60003/60004/60005/20003/50001
     */
    PayResultVO pay(Long orderId, PayRequest request);

    /**
     * 支付回调（文档 10.4.3），幂等：同一幂等键或同一订单的第二条成功流水都返回 duplicated=true。
     * 该接口不需要登录（模拟网关调用），审计的操作人取订单持有人。
     *
     * @throws com.campus.event.common.exception.BizException 60001/60005
     */
    CallbackResultVO callback(PaymentCallbackRequest request);
}
