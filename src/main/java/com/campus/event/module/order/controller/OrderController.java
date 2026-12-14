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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "M7 订单与支付", description = "付费票下单、支付、取消、退款与流水（文档第 10 章）")
@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderService orderService;
    private final PaymentService paymentService;

    public OrderController(OrderService orderService, PaymentService paymentService) {
        this.orderService = orderService;
        this.paymentService = paymentService;
    }

    @Operation(summary = "付费票下单",
            description = "扣票种库存并生成 PENDING 订单，order_item 记录价格快照；Idempotency-Key 请求头可空，"
                    + "真正防重靠 uk_order_user_active_session。返回 expireTime，默认 15 分钟未支付自动关单。"
                    + "限 PARTICIPANT / ORGANIZER。")
    @PostMapping("/orders")
    public Result<OrderCreatedVO> create(
            @RequestHeader(name = BizConstants.IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody OrderCreateRequest request) {
        return Result.ok(orderService.create(request, idempotencyKey),
                "下单成功，请在 " + BizConstants.ORDER_EXPIRE_MINUTES + " 分钟内完成支付");
    }

    @Operation(summary = "我的订单", description = "按状态分页查询当前用户的订单，按创建时间倒序。只要求登录。")
    @GetMapping("/orders/my")
    public Result<PageResult<OrderListItemVO>> myOrders(OrderQuery query) {
        return Result.ok(orderService.myOrders(query));
    }

    @Operation(summary = "订单详情",
            description = "返回订单、明细快照、支付流水与回填的报名信息；非本人且非 ADMIN 返回 403。只要求登录。")
    @GetMapping("/orders/{id}")
    public Result<OrderDetailVO> detail(@PathVariable Long id) {
        return Result.ok(orderService.detail(id));
    }

    @Operation(summary = "模拟支付",
            description = "校验金额与订单归属后把 PENDING 置 PAID，生成报名并回填 registrationId，写支付流水与订单审计；"
                    + "订单已支付时返回首次结果。只要求登录，归属在 Service 校验。")
    @PostMapping("/orders/{id}/pay")
    public Result<PayResultVO> pay(@PathVariable Long id, @Valid @RequestBody PayRequest request) {
        return Result.ok(paymentService.pay(id, request), "支付成功");
    }

    @Operation(summary = "取消订单",
            description = "仅 PENDING 可取消，回补票种库存与场次 booked 后置 CANCELLED；已支付订单请走退款。只要求登录。")
    @PostMapping("/orders/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return Result.ok(null, "订单已取消");
    }

    @Operation(summary = "退款",
            description = "要求票种可退、开场前 2 小时以上、未签到；成功后订单置 REFUNDED、报名置 REFUNDED 并回补库存，"
                    + "写退款流水、TICKET_REFUND 审计与 REFUND 通知。请求体可空，金额以订单金额为准。只要求登录。")
    @PostMapping("/orders/{id}/refund")
    public Result<RefundResultVO> refund(@PathVariable Long id,
                                         @Valid @RequestBody(required = false) RefundRequest request) {
        return Result.ok(orderService.refund(id, request), "退款成功");
    }

    @Operation(summary = "支付流水列表",
            description = "返回该订单的全部支付流水（含失败与退款），按时间倒序，供对账与排障。只要求登录。")
    @GetMapping("/orders/{id}/payments")
    public Result<List<PaymentVO>> payments(@PathVariable Long id) {
        return Result.ok(orderService.payments(id));
    }
}
