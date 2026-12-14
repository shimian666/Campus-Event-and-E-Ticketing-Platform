package com.campus.event.module.order.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.exception.BizDataException;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.exception.GlobalExceptionHandler;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.order.service.OrderService;
import com.campus.event.module.order.service.PaymentService;
import com.campus.event.module.order.vo.CallbackResultVO;
import com.campus.event.module.order.vo.OrderConflictVO;
import com.campus.event.module.order.vo.OrderCreateVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderSummaryVO;
import com.campus.event.module.order.vo.PayResultVO;
import com.campus.event.module.order.vo.PaymentVO;
import com.campus.event.module.order.vo.RegistrationBriefVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M7 接口层测试：MockMvc 单机版，不加载容器、不连库。
 * <p>
 * 只验「路由 + 统一外壳 + 参数校验 + 错误码映射」，业务判定在
 * {@code OrderServiceImplTest} / {@code PaymentServiceImplTest}，SQL 在 {@code OrderMapperH2Test}。
 * <p>
 * 重点钉死两件事：
 * <ul>
 *   <li><b>60002 必须带 data</b>：重复下单时前端要拿已有订单 id 跳「继续支付」，
 *       这是 {@code BizDataException} 存在的唯一理由；</li>
 *   <li><b>回调不需要登录</b>：网关没有用户会话，给它加鉴权等于整条支付链路失效。</li>
 * </ul>
 */
class OrderControllerTest {

    private OrderService orderService;
    private PaymentService paymentService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        orderService = mock(OrderService.class);
        paymentService = mock(PaymentService.class);
        CurrentUser currentUser = new CurrentUser(true);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new OrderController(orderService, paymentService, currentUser),
                        new PaymentCallbackController(paymentService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    @DisplayName("POST /api/orders：未登录 20001")
    void create_unauthorized() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":31,\"ticketTypeId\":52}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(20001));
    }

    @Test
    @DisplayName("POST /api/orders：缺参数 10001，data 里带字段级错误")
    void create_paramInvalid() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header("X-User-Id", "15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":31}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.data[0].field").value("ticketTypeId"));
    }

    @Test
    @DisplayName("POST /api/orders：重复下单 60002，data 必须带已有订单 id 与截止时间")
    void create_duplicateOrder() throws Exception {
        OrderConflictVO conflict = new OrderConflictVO();
        conflict.setOrderId(76L);
        conflict.setExpireTime("2026-12-13 20:58:00");
        when(orderService.create(anyLong(), any())).thenThrow(
                new BizDataException(ErrorCode.ORDER_STATUS_INVALID, "你有一笔待支付订单，请先完成或取消", conflict));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Id", "15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":31,\"ticketTypeId\":52}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(60002))
                .andExpect(jsonPath("$.data.orderId").value(76))
                .andExpect(jsonPath("$.data.expireTime").value("2026-12-13 20:58:00"));
    }

    @Test
    @DisplayName("POST /api/orders：成功返回订单号与 serverTime（前端算倒计时要用）")
    void create_success() throws Exception {
        OrderCreateVO vo = new OrderCreateVO();
        vo.setId(77L);
        vo.setOrderNo("O20261213220077");
        vo.setAmount("68.00");
        vo.setStatus("PENDING");
        vo.setExpireTime("2026-12-13 21:05:00");
        vo.setServerTime("2026-12-13 20:50:00");
        when(orderService.create(eq(15L), any())).thenReturn(vo);

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Id", "15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":31,\"ticketTypeId\":52}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.orderNo").value("O20261213220077"))
                .andExpect(jsonPath("$.data.amount").value("68.00"))
                .andExpect(jsonPath("$.data.serverTime").value("2026-12-13 20:50:00"));
    }

    @Test
    @DisplayName("GET /api/orders/my：分页外壳五字段齐全")
    void myOrders() throws Exception {
        OrderSummaryVO item = new OrderSummaryVO();
        item.setId(77L);
        item.setStatus("PENDING");
        item.setCanPay(true);
        when(orderService.myOrders(eq(15L), any()))
                .thenReturn(PageResult.of(List.of(item), 1L, 1, 10));

        mockMvc.perform(get("/api/orders/my").header("X-User-Id", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.pages").value(1))
                .andExpect(jsonPath("$.data.records[0].canPay").value(true));
    }

    @Test
    @DisplayName("GET /api/orders/{id}：越权 20003（不是 404）")
    void detail_forbidden() throws Exception {
        when(orderService.detail(eq(15L), isNull(), eq(77L)))
                .thenThrow(new BizException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/orders/77").header("X-User-Id", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(20003));
    }

    @Test
    @DisplayName("POST /api/orders/{id}/pay：返回票码，前端直接跳票夹")
    void pay_success() throws Exception {
        PayResultVO vo = new PayResultVO();
        vo.setOrderId(77L);
        vo.setOrderNo("O20261213220077");
        vo.setStatus("PAID");
        vo.setPaymentNo("P20261213205231001");
        RegistrationBriefVO reg = new RegistrationBriefVO();
        reg.setId(209L);
        reg.setTicketCode("EVT8M2N6R4TC9W1Z5");
        reg.setStatus("REGISTERED");
        vo.setRegistration(reg);
        when(paymentService.pay(eq(15L), eq(77L), any())).thenReturn(vo);

        mockMvc.perform(post("/api/orders/77/pay")
                        .header("X-User-Id", "15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":68.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.registration.ticketCode").value("EVT8M2N6R4TC9W1Z5"));
    }

    @Test
    @DisplayName("POST /api/orders/{id}/pay：金额不符 60005")
    void pay_amountMismatch() throws Exception {
        when(paymentService.pay(eq(15L), eq(77L), any()))
                .thenThrow(new BizException(ErrorCode.PAY_AMOUNT_MISMATCH));

        mockMvc.perform(post("/api/orders/77/pay")
                        .header("X-User-Id", "15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":0.01}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(60005));
    }

    @Test
    @DisplayName("POST /api/orders/{id}/refund：请求体可空（原因不填也能退）")
    void refund_withoutBody() throws Exception {
        OrderDetailVO vo = new OrderDetailVO();
        vo.setId(77L);
        vo.setStatus("REFUNDED");
        when(orderService.refund(eq(15L), isNull(), eq(77L), isNull())).thenReturn(vo);

        mockMvc.perform(post("/api/orders/77/refund").header("X-User-Id", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("REFUNDED"));

        verify(orderService).refund(15L, null, 77L, null);
    }

    @Test
    @DisplayName("GET /api/orders/{id}/payments：返回流水数组（含失败记录）")
    void payments() throws Exception {
        PaymentVO success = new PaymentVO();
        success.setPaymentNo("P20261213205231001");
        success.setStatus("SUCCESS");
        PaymentVO failed = new PaymentVO();
        failed.setStatus("FAILED");
        failed.setFailReason("银行卡余额不足");
        when(orderService.payments(eq(15L), isNull(), eq(77L))).thenReturn(List.of(failed, success));

        mockMvc.perform(get("/api/orders/77/payments").header("X-User-Id", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].failReason").value("银行卡余额不足"));
    }

    @Test
    @DisplayName("POST /api/payments/callback：不需要登录，重复投递返回 code=0 且 duplicated=true")
    void callback_duplicated() throws Exception {
        when(paymentService.handleCallback(any())).thenReturn(CallbackResultVO.of(true, 77L));

        mockMvc.perform(post("/api/payments/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderNo":"O20261213220077","paymentNo":"P20261213205231001",
                                 "idempotencyKey":"cb-1","amount":68.00,"success":true,"channel":"MOCK"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.duplicated").value(true))
                .andExpect(jsonPath("$.data.orderId").value(77));
    }

    @Test
    @DisplayName("POST /api/payments/callback：缺幂等键 10001（幂等是回调的硬要求）")
    void callback_paramInvalid() throws Exception {
        mockMvc.perform(post("/api/payments/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderNo\":\"O1\",\"paymentNo\":\"P1\",\"amount\":68.00,\"success\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.data[0].field").value("idempotencyKey"));
    }
}
