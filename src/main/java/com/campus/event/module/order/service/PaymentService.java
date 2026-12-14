package com.campus.event.module.order.service;

import com.campus.event.module.order.dto.PayOrderReq;
import com.campus.event.module.order.dto.PaymentCallbackReq;
import com.campus.event.module.order.vo.CallbackResultVO;
import com.campus.event.module.order.vo.PayResultVO;

/**
 * M7 支付（文档 10.4.2 / 10.4.3）。
 * <p>
 * 本项目不接真实网关，但流程按真实形态实现：<b>发起支付</b>只生成流水，
 * <b>回调</b>确认后改 SUCCESS 并回填订单与报名。「模拟支付」接口把这两步在一次调用里串起来，
 * 同时保留独立的回调接口用于演示幂等——两条路径共用同一段确认逻辑，不能各写一份，
 * 否则「模拟支付能过、回调过不了」这类只在演示时暴露的 bug 会一直存在。
 * <p>
 * 幂等的两层都在数据库（uk_pay_idem / uk_pay_active_order），代码只负责把
 * DuplicateKeyException 翻译成 duplicated=true，绝不向上抛错。
 */
public interface PaymentService {

    /**
     * 发起并完成模拟支付（POST /api/orders/{id}/pay）。
     * <p>
     * 先插 PENDING 流水再改成 SUCCESS，是刻意保留真实网关的两阶段形态：
     * 若一步到位直接插 SUCCESS，「发起」与「确认」就没有可观测的分界，
     * 演示幂等时就无法解释「为什么同一订单只能有一条成功流水」。
     *
     * @param req 含用户确认的金额，必须等于订单金额（60005）
     */
    PayResultVO pay(Long userId, Long orderId, PayOrderReq req);

    /**
     * 支付结果回调（POST /api/payments/callback）：永远返回成功，用 duplicated 表达重复投递。
     */
    CallbackResultVO handleCallback(PaymentCallbackReq req);
}
