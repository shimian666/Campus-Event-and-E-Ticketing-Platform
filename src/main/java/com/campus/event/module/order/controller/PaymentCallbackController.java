package com.campus.event.module.order.controller;

import com.campus.event.common.result.Result;
import com.campus.event.module.order.dto.PaymentCallbackRequest;
import com.campus.event.module.order.service.PaymentService;
import com.campus.event.module.order.vo.CallbackResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 支付回调入口（文档 10.4.3）。
 *
 * <p>这个接口在 TokenInterceptor 里属于匿名路径：真实场景由网关内网调用，
 * 没有用户令牌。它不做角色判定，也不读 CurrentUser——审计的操作人取订单持有人。
 *
 * <p>重复投递返回 code=0 + duplicated=true，而不是 60006：
 * 回调报错会让网关无限重试，重复对回调来说不是错误。
 */
@Tag(name = "M7 支付回调", description = "模拟支付网关回调（文档第 10 章）")
@RestController
@RequestMapping("/api/payments")
public class PaymentCallbackController {

    private final PaymentService paymentService;

    public PaymentCallbackController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Operation(summary = "支付回调（幂等）",
            description = "模拟网关内网调用，匿名路径，不读 CurrentUser；靠订单号 + idempotencyKey 定位。"
                    + "重复投递返回 code=0 且 duplicated=true，而不是报错——回调报错会引发网关无限重试。")
    @PostMapping("/callback")
    public Result<CallbackResultVO> callback(@Valid @RequestBody PaymentCallbackRequest request) {
        return Result.ok(paymentService.callback(request));
    }
}
