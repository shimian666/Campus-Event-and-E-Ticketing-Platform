package com.campus.event.module.order.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.order.dto.OrderCreateRequest;
import com.campus.event.module.order.dto.OrderQuery;
import com.campus.event.module.order.dto.RefundRequest;
import com.campus.event.module.order.vo.OrderCreatedVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderListItemVO;
import com.campus.event.module.order.vo.PaymentVO;
import com.campus.event.module.order.vo.RefundResultVO;

import java.util.List;

/**
 * M7 订单服务，对应需求文档第 10 章。
 *
 * <p>契约（M10、M11 会直接调用，签名不要随意改）：
 * <ul>
 *   <li>只有付费票走订单；免费票在 M6 直接生成报名，本模块不为它建任何记录；</li>
 *   <li>库存在下单时扣、取消 / 超时 / 退款时回补，扣减唯一入口是 M5 的 TicketService；</li>
 *   <li>状态变更全部是条件更新，影响 0 行即非法流转，不存在「先查后改」；</li>
 *   <li>支付成功后的报名由 M6 的 {@code createForPaidOrder} 生成，本模块不再扣库存。</li>
 * </ul>
 */
public interface OrderService {

    /**
     * 创建订单（文档 10.4.1）：校验活动与场次 → 校验票种可售 → 扣库存 → 占名额 → 写订单与明细。
     *
     * @param idempotencyKey 请求头 Idempotency-Key，可空；幂等最终由 uk_order_user_active_session 兜底
     * @throws com.campus.event.common.exception.BizException
     *         30005/30002/30007/30008/40001/40004/40005/40003/40002/40007/50001/60002
     */
    OrderCreatedVO create(OrderCreateRequest request, String idempotencyKey);

    /** 我的订单（文档 10.3 第 2 条），canPay / canCancel / canRefund 由服务端算好。 */
    PageResult<OrderListItemVO> myOrders(OrderQuery query);

    /**
     * 订单详情（文档 10.3 第 3 条），权限为本人 / ADMIN，含明细快照与支付流水。
     *
     * @throws com.campus.event.common.exception.BizException 60001 / 20003
     */
    OrderDetailVO detail(Long id);

    /**
     * 取消未支付订单（文档 10.4.4）：PENDING → CANCELLED，回补名额与库存，同一事务。
     * 已是 CANCELLED 时直接返回，不当作错误。
     *
     * @throws com.campus.event.common.exception.BizException 60001/60002/20003
     */
    void cancel(Long id);

    /**
     * 退款（文档 10.4.5）。事务内顺序固定：订单 → 报名 → 支付流水 → 库存 +1 → 名额 -1 → 审计 → 通知。
     *
     * @throws com.campus.event.common.exception.BizException 60001/60002/20003/50003/50004
     */
    RefundResultVO refund(Long id, RefundRequest request);

    /** 订单支付流水列表（文档 10.3 第 8 条），权限为本人 / ADMIN。 */
    List<PaymentVO> payments(Long id);

    /**
     * 关闭一批超时未支付订单（文档 18.2），每单独立事务，返回实际关闭的条数。
     * 由 OrderExpireTask 定时调用，也可以手工触发做演示。
     */
    int expireOverdue();
}
