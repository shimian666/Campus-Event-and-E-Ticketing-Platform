package com.campus.event.module.order.controller;

import com.campus.event.common.result.Result;
import com.campus.event.module.order.dto.PaymentCallbackReq;
import com.campus.event.module.order.service.PaymentService;
import com.campus.event.module.order.vo.CallbackResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 支付回调（文档 10.4.3）。
 * <p>
 * 单独成类、不放在 OrderController 里，原因有两个：
 * <ol>
 *   <li><b>权限模型不同</b>：订单接口要求登录（取 CurrentUser）；回调是网关调用，没有用户身份，
 *       靠网络安全（内网 / 网关白名单 / 签名）而非会话鉴权。混在订单接口里，
 *       以后给 {@code /api/orders/**} 加登录拦截时很容易把这一个也拦掉，导致回调全 401；</li>
 *   <li><b>URL 前缀不同</b>：文档定的是 {@code /api/payments/**}，与订单的 {@code /api/orders/**} 分开，
 *       前端拦截器、网关路由、限流策略都会按前缀配置。</li>
 * </ol>
 * 本项目不验签（模拟网关），真实接入时必须在此处校验 sign，并限制来源 IP。
 */
@Tag(name = "M7 支付回调", description = "模拟第三方网关的支付结果通知，幂等")
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentCallbackController {

    private final PaymentService paymentService;

    /**
     * 回调入口：<b>永远返回 code=0</b>，用 {@code data.duplicated} 表达重复投递。
     * <p>
     * 支付网关把非 2xx / 非成功响应都当成「没收到」，会按退避策略重投最多 8 次；
     * 重复回调是常态而不是异常，所以「已经处理过」也必须回成功。
     * 只有「订单不存在」「金额不符」这类真错误才返回非 0（文档 10.4.3 的 60005 示例）。
     */
    @Operation(summary = "支付结果回调",
            description = "幂等：同一 idempotencyKey 只生效一次；重复投递返回 code=0 且 duplicated=true")
    @PostMapping("/callback")
    public Result<CallbackResultVO> callback(@Valid @RequestBody PaymentCallbackReq req) {
        return Result.ok(paymentService.handleCallback(req));
    }
}
