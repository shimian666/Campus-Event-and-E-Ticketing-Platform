package com.campus.event.module.registration.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.exception.BizDataException;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.exception.GlobalExceptionHandler;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.support.TicketQrCode;
import com.campus.event.module.registration.vo.CancelRegistrationVO;
import com.campus.event.module.registration.vo.RegistrationCreateVO;
import com.campus.event.module.registration.vo.RegistrationItemVO;
import com.campus.event.module.registration.vo.TicketCheckinRecordVO;
import com.campus.event.module.registration.vo.TicketVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M6 接口层测试：MockMvc 单机版，不加载 Spring 容器、不连库。
 * <p>
 * 只验「路由 + 统一外壳 + 鉴权分支 + 二进制响应的例外」，
 * 业务判定在 {@code RegistrationRuleTest} 与 {@code RegistrationServiceImplTest}，
 * SQL 在 {@code RegistrationMapperH2Test}。
 * <p>
 * 特别注意 qrcode 这一条：它是全项目唯一不套 JSON 外壳的接口，
 * 必须钉死 Content-Type、缓存策略与真实 PNG 字节，否则很容易被后来的人「顺手统一」掉。
 */
class RegistrationControllerTest {

    private RegistrationService registrationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        registrationService = mock(RegistrationService.class);
        CurrentUser currentUser = new CurrentUser(true);   // true = 打开 dev-fallback（等价 dev profile）

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new RegistrationController(registrationService, currentUser))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    // ==================================================================
    // POST /api/registrations（文档 9.4.1）
    // ==================================================================

    @Test
    @DisplayName("POST /api/registrations：Idempotency-Key 原样传给 Service")
    void create_passesIdempotencyKey() throws Exception {
        RegistrationCreateVO vo = new RegistrationCreateVO();
        vo.setId(208L);
        vo.setRegistrationNo("R20261213000208");
        vo.setTicketCode("EVT7K3M9Q2XB5N8");
        vo.setStatus("REGISTERED");
        vo.setAmount("0.00");
        when(registrationService.create(eq(4L), any(), eq("3f2a9c1e-7b44"))).thenReturn(vo);

        mockMvc.perform(post("/api/registrations")
                        .header("X-User-Id", "4")
                        .header("Idempotency-Key", "3f2a9c1e-7b44")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":31,\"ticketTypeId\":51}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.registrationNo").value("R20261213000208"))
                .andExpect(jsonPath("$.data.ticketCode").value("EVT7K3M9Q2XB5N8"));

        verify(registrationService).create(eq(4L), any(), eq("3f2a9c1e-7b44"));
    }

    @Test
    @DisplayName("POST /api/registrations：不带幂等键也能提交（降级为唯一键防重）")
    void create_withoutIdempotencyKey() throws Exception {
        when(registrationService.create(eq(4L), any(), isNull())).thenReturn(new RegistrationCreateVO());

        mockMvc.perform(post("/api/registrations")
                        .header("X-User-Id", "4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":31,\"ticketTypeId\":51}"))
                .andExpect(jsonPath("$.code").value(0));

        verify(registrationService).create(eq(4L), any(), isNull());
    }

    @Test
    @DisplayName("POST /api/registrations：缺 sessionId 走 @Valid → 10001")
    void create_missingSessionId() throws Exception {
        mockMvc.perform(post("/api/registrations")
                        .header("X-User-Id", "4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketTypeId\":51}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("POST /api/registrations：未登录 → 20001")
    void create_unauthorized() throws Exception {
        mockMvc.perform(post("/api/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":31,\"ticketTypeId\":51}"))
                .andExpect(jsonPath("$.code").value(20001));
    }

    @Test
    @DisplayName("POST /api/registrations：付费票 40007，data.orderPath 指向订单接口")
    void create_paidTicket() throws Exception {
        when(registrationService.create(eq(4L), any(), any()))
                .thenThrow(new BizDataException(ErrorCode.TICKET_NOT_PAID,
                        "该票种需通过订单支付后获得电子票", Map.of("orderPath", "/api/orders")));

        mockMvc.perform(post("/api/registrations")
                        .header("X-User-Id", "4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":31,\"ticketTypeId\":52}"))
                .andExpect(jsonPath("$.code").value(40007))
                .andExpect(jsonPath("$.data.orderPath").value("/api/orders"));
    }

    // ==================================================================
    // POST /api/registrations/{id}/cancel（文档 9.4.6）
    // ==================================================================

    @Test
    @DisplayName("POST /{id}/cancel：返回 CANCELLED 与两条回补结果")
    void cancel_ok() throws Exception {
        CancelRegistrationVO vo = new CancelRegistrationVO();
        vo.setId(208L);
        vo.setStatus("CANCELLED");
        vo.setReleasedStock(true);
        vo.setReleasedSeat(true);
        when(registrationService.cancel(eq(4L), any(), eq(208L))).thenReturn(vo);

        mockMvc.perform(post("/api/registrations/208/cancel").header("X-User-Id", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.releasedStock").value(true))
                .andExpect(jsonPath("$.data.releasedSeat").value(true));
    }

    @Test
    @DisplayName("POST /{id}/cancel：付费票 50004，data.orderId 指向退款")
    void cancel_paidTicket() throws Exception {
        when(registrationService.cancel(eq(4L), any(), eq(208L)))
                .thenThrow(new BizDataException(ErrorCode.REFUND_NOT_ALLOWED,
                        "付费票请通过订单申请退款", Map.of("orderId", 77L)));

        mockMvc.perform(post("/api/registrations/208/cancel").header("X-User-Id", "4"))
                .andExpect(jsonPath("$.code").value(50004))
                .andExpect(jsonPath("$.data.orderId").value(77));
    }

    // ==================================================================
    // GET /api/registrations/{id}/checkin-record
    // ==================================================================

    @Test
    @DisplayName("GET /{id}/checkin-record：返回记录数组（含失败记录）")
    void checkinRecords_ok() throws Exception {
        TicketCheckinRecordVO success = new TicketCheckinRecordVO();
        success.setId(901L);
        success.setResult("SUCCESS");
        success.setMessage("核验成功，请入场");
        success.setCheckerName("张*");
        TicketCheckinRecordVO expired = new TicketCheckinRecordVO();
        expired.setId(900L);
        expired.setResult("EXPIRED");
        expired.setMessage("不在可入场时间内");
        when(registrationService.checkinRecords(eq(4L), any(), eq(208L)))
                .thenReturn(List.of(success, expired));

        mockMvc.perform(get("/api/registrations/208/checkin-record").header("X-User-Id", "4"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].result").value("SUCCESS"))
                .andExpect(jsonPath("$.data[1].result").value("EXPIRED"));
    }

    // ==================================================================
    // 原有只读接口
    // ==================================================================

    @Test
    @DisplayName("GET /api/registrations/my：未登录返回 20001")
    void my_unauthorized() throws Exception {
        mockMvc.perform(get("/api/registrations/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(20001));
    }

    @Test
    @DisplayName("GET /api/registrations/my：正常返回统一外壳 + 分页结构")
    void my_ok() throws Exception {
        when(registrationService.myRegistrations(eq(4L), any()))
                .thenReturn(PageResult.empty(1, 10));

        mockMvc.perform(get("/api/registrations/my")
                        .header("X-User-Id", "4")
                        .param("scope", "upcoming"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.page").value(1));
    }

    @Test
    @DisplayName("GET /api/registrations/{id}：报错码由 Service 决定，50002 原样透出")
    void detail_notFound() throws Exception {
        when(registrationService.detail(eq(4L), any(), eq(999L)))
                .thenThrow(new BizException(ErrorCode.REGISTRATION_NOT_FOUND));

        mockMvc.perform(get("/api/registrations/999").header("X-User-Id", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(50002))
                .andExpect(jsonPath("$.message").value("报名记录不存在"));
    }

    @Test
    @DisplayName("GET /api/registrations/{id}：把角色一起传给 Service（组织者校验依赖它）")
    void detail_passesRole() throws Exception {
        when(registrationService.detail(eq(2L), eq("ORGANIZER"), eq(208L)))
                .thenThrow(new BizException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/registrations/208")
                        .header("X-User-Id", "2")
                        .header("X-User-Role", "ORGANIZER"))
                .andExpect(jsonPath("$.code").value(20003));

        verify(registrationService).detail(2L, "ORGANIZER", 208L);
    }

    @Test
    @DisplayName("GET /api/registrations/{id}/ticket：票面字段与脱敏姓名")
    void ticket_ok() throws Exception {
        TicketVO vo = new TicketVO();
        vo.setRegistrationId(208L);
        vo.setHolderName("熊*");
        vo.setTicketCode("EVT7K3M9Q2XB5N8");
        vo.setStatus("REGISTERED");
        vo.setQrcodeUrl("/api/registrations/208/qrcode");
        when(registrationService.ticket(eq(4L), any(), eq(208L))).thenReturn(vo);

        mockMvc.perform(get("/api/registrations/208/ticket").header("X-User-Id", "4"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.holderName").value("熊*"))
                .andExpect(jsonPath("$.data.ticketCode").value("EVT7K3M9Q2XB5N8"))
                .andExpect(jsonPath("$.data.qrcodeUrl").value("/api/registrations/208/qrcode"));
    }

    @Test
    @DisplayName("GET /api/registrations/{id}/qrcode：image/png 二进制、不套 JSON 外壳、禁缓存")
    void qrcode_returnsPng() throws Exception {
        byte[] png = TicketQrCode.png("EVT7K3M9Q2XB5N8");
        when(registrationService.qrCode(eq(4L), any(), eq(208L))).thenReturn(png);

        byte[] body = mockMvc.perform(get("/api/registrations/208/qrcode").header("X-User-Id", "4"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsByteArray();

        // 真 PNG：89 50 4E 47；且不是空壳（300×300 的二维码正常在 1KB 以上）
        assertTrue(body.length > 500, "二维码 PNG 过小，可能没画出来：" + body.length);
        assertTrue((body[0] & 0xFF) == 0x89 && body[1] == 'P' && body[2] == 'N' && body[3] == 'G',
                "返回的不是 PNG 字节流");
    }

    @Test
    @DisplayName("GET /api/registrations/{id}/qrcode：票已失效时走统一外壳返回 50003")
    void qrcode_invalidStatus() throws Exception {
        when(registrationService.qrCode(eq(4L), any(), eq(208L)))
                .thenThrow(new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "该票已失效，二维码不可用"));

        mockMvc.perform(get("/api/registrations/208/qrcode").header("X-User-Id", "4"))
                .andExpect(jsonPath("$.code").value(50003));
    }
}
