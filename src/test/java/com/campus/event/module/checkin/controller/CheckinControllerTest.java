package com.campus.event.module.checkin.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.exception.GlobalExceptionHandler;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.checkin.service.CheckinService;
import com.campus.event.module.checkin.support.ScanOutcome;
import com.campus.event.module.checkin.vo.CheckinScanVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
 * M8 接口层测试：MockMvc 单机版，不加载容器、不连库。
 * <p>
 * 只验「路由 + 统一外壳 + 参数校验 + 两个非 JSON 响应」，判定逻辑在
 * {@code CheckinServiceImplTest}，SQL 在 {@code CheckinMapperH2Test}。
 * <p>
 * 重点钉死两件事：
 * <ul>
 *   <li>扫码失败必须 HTTP 200 且 **data.result 有值**（前端靠它切卡片颜色）；</li>
 *   <li>导出必须是带 BOM 的 CSV，不是 JSON 外壳。</li>
 * </ul>
 */
class CheckinControllerTest {

    private CheckinService checkinService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        checkinService = mock(CheckinService.class);
        CurrentUser currentUser = new CurrentUser(true);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new CheckinController(checkinService, currentUser))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    @DisplayName("POST /api/checkin/scan：未登录 20001")
    void scan_unauthorized() throws Exception {
        mockMvc.perform(post("/api/checkin/scan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketCode\":\"EVT1\",\"sessionId\":31}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(20001));
    }

    @Test
    @DisplayName("POST /api/checkin/scan：缺 ticketCode → 10001 + 字段级错误")
    void scan_invalidParam() throws Exception {
        mockMvc.perform(post("/api/checkin/scan")
                        .header("X-User-Id", "15")
                        .header("X-User-Role", "CHECKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":31}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.data[0].field").value("ticketCode"));
    }

    @Test
    @DisplayName("POST /api/checkin/scan：重复核验 → code=70002 且 data.result=DUPLICATE（HTTP 仍是 200）")
    void scan_duplicate_stillHttp200() throws Exception {
        CheckinScanVO data = new CheckinScanVO();
        data.setResult("DUPLICATE");
        data.setRegistrationId(208L);
        data.setFirstCheckInTime("2026-12-20 18:52:10");
        when(checkinService.scan(eq(15L), eq("CHECKER"), any()))
                .thenReturn(ScanOutcome.fail(ErrorCode.TICKET_DUPLICATED_CHECKIN,
                        "该票已于 18:52 核验入场", data));

        mockMvc.perform(post("/api/checkin/scan")
                        .header("X-User-Id", "15")
                        .header("X-User-Role", "CHECKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketCode\":\"EVT1\",\"sessionId\":31,\"deviceInfo\":\"iPad-Safari\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(70002))
                .andExpect(jsonPath("$.message").value("该票已于 18:52 核验入场"))
                .andExpect(jsonPath("$.data.result").value("DUPLICATE"))
                .andExpect(jsonPath("$.data.firstCheckInTime").value("2026-12-20 18:52:10"));
    }

    @Test
    @DisplayName("POST /api/checkin/scan：成功时 message 是「核验成功，请入场」，不是默认的 OK")
    void scan_success_keepsCustomMessage() throws Exception {
        CheckinScanVO data = new CheckinScanVO();
        data.setResult("SUCCESS");
        data.setRegistrationId(208L);
        data.setHolderName("熊*");
        when(checkinService.scan(eq(15L), eq("CHECKER"), any()))
                .thenReturn(ScanOutcome.success("核验成功，请入场", data));

        mockMvc.perform(post("/api/checkin/scan")
                        .header("X-User-Id", "15")
                        .header("X-User-Role", "CHECKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketCode\":\"EVT1\",\"sessionId\":31}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("核验成功，请入场"))
                .andExpect(jsonPath("$.data.holderName").value("熊*"));
    }

    @Test
    @DisplayName("GET /api/checkin/records：把角色一起交给 Service（组织者范围由它收窄）")
    void records_passesRole() throws Exception {
        when(checkinService.records(eq(2L), eq("ORGANIZER"), any())).thenReturn(PageResult.empty(1, 20));

        mockMvc.perform(get("/api/checkin/records")
                        .header("X-User-Id", "2")
                        .header("X-User-Role", "ORGANIZER")
                        .param("eventId", "21"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(0));

        verify(checkinService).records(eq(2L), eq("ORGANIZER"), any());
    }

    @Test
    @DisplayName("GET /api/checkin/statistics：参数非法时 10001 原样透出")
    void statistics_paramInvalid() throws Exception {
        when(checkinService.statistics(eq(15L), eq("CHECKER"), eq(null), eq(null)))
                .thenThrow(new BizException(ErrorCode.PARAM_INVALID, "活动 id 与场次 id 至少给一个"));

        mockMvc.perform(get("/api/checkin/statistics")
                        .header("X-User-Id", "15")
                        .header("X-User-Role", "CHECKER"))
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("GET /api/checkin/export：text/csv + BOM + 附件文件名，不走 JSON 外壳")
    void export_returnsCsvWithBom() throws Exception {
        byte[] csv = "\uFEFF报名单号,票码\r\nR001,EVT1\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        when(checkinService.exportCsv(eq(2L), eq("ORGANIZER"), eq(21L))).thenReturn(csv);

        byte[] body = mockMvc.perform(get("/api/checkin/export")
                        .header("X-User-Id", "2")
                        .header("X-User-Role", "ORGANIZER")
                        .param("eventId", "21"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"event_21_registrations.csv\""))
                .andReturn().getResponse().getContentAsByteArray();

        // EF BB BF = UTF-8 BOM，没有它 Excel 打开中文是乱码
        assertTrue(body.length > 3
                        && (body[0] & 0xFF) == 0xEF
                        && (body[1] & 0xFF) == 0xBB
                        && (body[2] & 0xFF) == 0xBF,
                "CSV 缺少 UTF-8 BOM");
    }

    @Test
    @DisplayName("POST /api/checkin/manual：补签被拒也走统一外壳（50003/70005 等由 Service 决定）")
    void manual_returnsOutcome() throws Exception {
        CheckinScanVO data = new CheckinScanVO();
        data.setResult("INVALID");
        when(checkinService.manual(eq(2L), eq("ORGANIZER"), any()))
                .thenReturn(ScanOutcome.fail(ErrorCode.TICKET_CANCELLED, "该票已取消或已退，不能补签", data));

        mockMvc.perform(post("/api/checkin/manual")
                        .header("X-User-Id", "2")
                        .header("X-User-Role", "ORGANIZER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registrationId\":208,\"reason\":\"手机没电\"}"))
                .andExpect(jsonPath("$.code").value(70005))
                .andExpect(jsonPath("$.data.result").value("INVALID"));
    }
}
