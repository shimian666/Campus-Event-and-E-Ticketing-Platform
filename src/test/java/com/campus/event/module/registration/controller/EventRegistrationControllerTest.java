package com.campus.event.module.registration.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.exception.GlobalExceptionHandler;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/**
 * M6 第 7 号接口（活动报名名单）的接口层测试。
 * <p>
 * 单独一个类，因为这个接口挂在 /api/events/{eventId}/registrations 下，
 * 由 {@link EventRegistrationController} 承载——路由拼错（比如少一段 registrations）
 * 是这类接口最常见的错误，必须有一条测试真的按完整路径请求一次。
 */
class EventRegistrationControllerTest {

    private RegistrationService registrationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        registrationService = mock(RegistrationService.class);
        CurrentUser currentUser = new CurrentUser(true);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new EventRegistrationController(registrationService, currentUser))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    @DisplayName("GET /api/events/{eventId}/registrations：分页结构 + 学号脱敏字段")
    void list_ok() throws Exception {
        EventRegistrationItemVO item = new EventRegistrationItemVO();
        item.setId(208L);
        item.setRegistrationNo("R20261213000208");
        item.setRealName("熊步云");
        item.setStudentNo("2024****39");
        item.setStatus("REGISTERED");
        when(registrationService.eventRegistrations(eq(2L), eq("ORGANIZER"), eq(21L), any()))
                .thenReturn(PageResult.of(List.of(item), 1, 1, 10));

        mockMvc.perform(get("/api/events/21/registrations")
                        .header("X-User-Id", "2")
                        .header("X-User-Role", "ORGANIZER")
                        .param("sessionId", "31"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].realName").value("熊步云"))
                .andExpect(jsonPath("$.data.records[0].studentNo").value("2024****39"));

        verify(registrationService).eventRegistrations(eq(2L), eq("ORGANIZER"), eq(21L), any());
    }

    @Test
    @DisplayName("GET /api/events/{eventId}/registrations：非本活动组织者 20003")
    void list_forbidden() throws Exception {
        when(registrationService.eventRegistrations(eq(15L), eq("ORGANIZER"), eq(21L), any()))
                .thenThrow(new BizException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/events/21/registrations")
                        .header("X-User-Id", "15")
                        .header("X-User-Role", "ORGANIZER"))
                .andExpect(jsonPath("$.code").value(20003));
    }

    @Test
    @DisplayName("GET /api/events/{eventId}/registrations：活动不存在 30001")
    void list_eventNotFound() throws Exception {
        when(registrationService.eventRegistrations(eq(1L), eq("ADMIN"), eq(999L), any()))
                .thenThrow(new BizException(ErrorCode.EVENT_NOT_FOUND));

        mockMvc.perform(get("/api/events/999/registrations")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(jsonPath("$.code").value(30001));
    }

    @Test
    @DisplayName("GET /api/events/{eventId}/registrations：未登录 20001")
    void list_unauthorized() throws Exception {
        mockMvc.perform(get("/api/events/21/registrations"))
                .andExpect(jsonPath("$.code").value(20001));
    }
}
