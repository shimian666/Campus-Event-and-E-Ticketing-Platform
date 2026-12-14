package com.campus.event.module.order.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.order.dto.CreateOrderReq;
import com.campus.event.module.order.dto.OrderQueryReq;
import com.campus.event.module.order.dto.PayOrderReq;
import com.campus.event.module.order.dto.RefundOrderReq;
import com.campus.event.module.order.service.OrderService;
import com.campus.event.module.order.service.PaymentService;
import com.campus.event.module.order.vo.OrderCreateVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderSummaryVO;
import com.campus.event.module.order.vo.PayResultVO;
import com.campus.event.module.order.vo.PaymentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * M7 订单接口（文档 10.3 的 1/2/3/4/6/7/8 号）。
 * <p>
 * Controller 只做「取当前用户 → 调 Service → 包外壳」；校验、状态机、事务、权限判定全在 Service。
 * <p>
 * 关于文档示例里的 {@code Idempotency-Key} 请求头：本实现没有用它，因为有一条更强的约束——
 * {@code uk_order_user_active_session}「同一用户同一场次只能有一笔进行中的订单」。
 * 前端漏传、重传、并发双击都会被它拦住并返回 60002（带已有订单 id），
 * 而请求头只能防「同一次提交的重试」，防不住「用户又点了一次下单」。
 * 所以这里把它记为「不需要」，而不是「先收下再忽略」。
 */
@Tag(name = "M7 订单与支付", description = "付费票下单、我的订单、订单详情、模拟支付、取消、退款、支付流水")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final PaymentService paymentService;
    private final CurrentUser currentUser;

    @Operation(summary = "创建订单", description = "只能买付费票；已售罄 40002、重复下单 60002（data 带已有订单 id 与截止时间）")
    @PostMapping
    public Result<OrderCreateVO> create(@Valid @RequestBody CreateOrderReq req) {
        Long userId = currentUser.requireUserId();
        // message 与文档 10.4.1 一致：这句提示要直接显示给用户（内含「15 分钟内支付」的关键信息），
        // 用统一的 "OK" 会把唯一的时限提示丢掉
        return Result.of(Result.SUCCESS_CODE, "下单成功，请在 15 分钟内完成支付",
                orderService.create(userId, req));
    }

    @Operation(summary = "我的订单", description = "按状态筛选，按场次开始时间倒序；canPay/canCancel/canRefund 由服务端算好")
    @GetMapping("/my")
    public Result<PageResult<OrderSummaryVO>> myOrders(OrderQueryReq req) {
        Long userId = currentUser.requireUserId();
        return Result.ok(orderService.myOrders(userId, req));
    }

    @Operation(summary = "订单详情", description = "含明细快照、支付流水与票码；本人 / ADMIN，其余 20003")
    @GetMapping("/{id}")
    public Result<OrderDetailVO> detail(@PathVariable("id") Long id) {
        Long userId = currentUser.requireUserId();
        return Result.ok(orderService.detail(userId, currentUser.roleOrNull(), id));
    }

    @Operation(summary = "发起模拟支付", description = "金额必须等于订单金额（60005）；已支付 60004、已超时 60003；成功后返回票码")
    @PostMapping("/{id}/pay")
    public Result<PayResultVO> pay(@PathVariable("id") Long id, @Valid @RequestBody PayOrderReq req) {
        Long userId = currentUser.requireUserId();
        return Result.of(Result.SUCCESS_CODE, "支付成功", paymentService.pay(userId, id, req));
    }

    @Operation(summary = "取消订单", description = "仅待支付可取消，回补库存与名额；状态不符 60002")
    @PostMapping("/{id}/cancel")
    public Result<OrderSummaryVO> cancel(@PathVariable("id") Long id) {
        Long userId = currentUser.requireUserId();
        return Result.ok(orderService.cancel(userId, currentUser.roleOrNull(), id));
    }

    /**
     * 退款：请求体可空（原因可填可不填），所以 {@code required = false}。
     * 若写成必传，前端不填原因就会在参数绑定阶段失败，拿不到「退款成功」以外的任何提示。
     */
    @Operation(summary = "申请退款", description = "仅已支付且未签到、可退票种、场次未开始；模拟即时通过")
    @PostMapping("/{id}/refund")
    public Result<OrderDetailVO> refund(@PathVariable("id") Long id,
                                        @Valid @RequestBody(required = false) RefundOrderReq req) {
        Long userId = currentUser.requireUserId();
        String reason = req == null ? null : req.getReason();
        return Result.ok(orderService.refund(userId, currentUser.roleOrNull(), id, reason));
    }

    @Operation(summary = "订单支付流水", description = "按时间正序，含失败记录；本人 / ADMIN")
    @GetMapping("/{id}/payments")
    public Result<List<PaymentVO>> payments(@PathVariable("id") Long id) {
        Long userId = currentUser.requireUserId();
        return Result.ok(orderService.payments(userId, currentUser.roleOrNull(), id));
    }
}
