package com.campus.event.module.order.controller;

import com.campus.event.common.constant.BizConstants;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.order.dto.OrderCreateRequest;
import com.campus.event.module.order.dto.OrderQuery;
import com.campus.event.module.order.dto.PayRequest;
import com.campus.event.module.order.dto.RefundRequest;
import com.campus.event.module.order.service.OrderService;
import com.campus.event.module.order.service.PaymentService;
import com.campus.event.module.order.vo.OrderCreatedVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderListItemVO;
import com.campus.event.module.order.vo.PayResultVO;
import com.campus.event.module.order.vo.PaymentVO;
import com.campus.event.module.order.vo.RefundResultVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 订单接口，路径与文档 10.3 的接口清单一一对应。
 *
 * <p>三条约定：
 * <ul>
 *   <li>下单带 Idempotency-Key（可空），真正兜底的是 uk_order_user_active_session；</li>
 *   <li>支付与回调分在两个 Controller：回调是模拟网关入口，不进 JWT 鉴权，
 *       业务上也不接受登录身份，靠订单号 + 幂等键定位；</li>
 *   <li>Controller 只做绑定与包装，状态判断、归属校验全部在 Service。</li>
 * </ul>
 *
 * <p>权限：下单限 PARTICIPANT / ORGANIZER；其余接口只要登录，
 * 数据归属在 Service 里按「本人 / ADMIN」判定（文档 10.3）。
 */
@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderService orderService;
    private final PaymentService paymentService;

    public OrderController(OrderService orderService, PaymentService paymentService) {
        this.orderService = orderService;
        this.paymentService = paymentService;
    }

    @PostMapping("/orders")
    public Result<OrderCreatedVO> create(
            @RequestHeader(name = BizConstants.IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody OrderCreateRequest request) {
        return Result.ok(orderService.create(request, idempotencyKey),
                "下单成功，请在 " + BizConstants.ORDER_EXPIRE_MINUTES + " 分钟内完成支付");
    }

    @GetMapping("/orders/my")
    public Result<PageResult<OrderListItemVO>> myOrders(OrderQuery query) {
        return Result.ok(orderService.myOrders(query));
    }

    @GetMapping("/orders/{id}")
    public Result<OrderDetailVO> detail(@PathVariable Long id) {
        return Result.ok(orderService.detail(id));
    }

    @PostMapping("/orders/{id}/pay")
    public Result<PayResultVO> pay(@PathVariable Long id, @Valid @RequestBody PayRequest request) {
        return Result.ok(paymentService.pay(id, request), "支付成功");
    }

    @PostMapping("/orders/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return Result.ok(null, "订单已取消");
    }

    @PostMapping("/orders/{id}/refund")
    public Result<RefundResultVO> refund(@PathVariable Long id,
                                         @Valid @RequestBody(required = false) RefundRequest request) {
        return Result.ok(orderService.refund(id, request), "退款成功");
    }

    @GetMapping("/orders/{id}/payments")
    public Result<List<PaymentVO>> payments(@PathVariable Long id) {
        return Result.ok(orderService.payments(id));
    }
}
