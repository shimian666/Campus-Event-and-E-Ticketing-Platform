package com.campus.event.module.notice.controller;

import com.campus.event.common.context.CurrentUser;
import com.campus.event.common.exception.GlobalExceptionHandler;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.notice.dto.NoticeQueryReq;
import com.campus.event.module.notice.service.NoticeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M9 接口层测试：只起 MockMvc 单机版，不加载 Spring 容器、不连数据库。
 * <p>
 * 验证的是「路由 + 参数校验 + 统一外壳 + 权限分支」四件事，业务逻辑在 ServiceTest 里覆盖。
 * 鉴权用 dev-fallback 的请求头模拟，等 M1 接入 JWT 后这套请求头换成真实令牌即可。
 */
class NoticeControllerTest {

    private NoticeService noticeService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        noticeService = mock(NoticeService.class);
        // 第二个参数 true = 打开 dev-fallback，等价于 application-dev.yml
        CurrentUser currentUser = new CurrentUser(true);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new NoticeController(noticeService, currentUser),
                        new AdminNoticeController(noticeService, currentUser))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    @DisplayName("GET /api/notices：正常返回统一外壳 + 分页结构")
    void myNotices_ok() throws Exception {
        when(noticeService.myNotices(eq(15L), any(NoticeQueryReq.class)))
                .thenReturn(PageResult.empty(1, 10));

        mockMvc.perform(get("/api/notices")
                        .header("X-User-Id", "15")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("OK"))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pages").value(0));
    }

    @Test
    @DisplayName("GET /api/notices：没有登录身份时返回 20001")
    void myNotices_unauthorized() throws Exception {
        mockMvc.perform(get("/api/notices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(20001));
    }

    @Test
    @DisplayName("GET /api/notices/unread-count：返回 unread 字段")
    void unreadCount() throws Exception {
        when(noticeService.unreadCount(15L)).thenReturn(4);

        mockMvc.perform(get("/api/notices/unread-count").header("X-User-Id", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.unread").value(4));
    }

    @Test
    @DisplayName("POST /api/notices/{id}/read：把 id 与当前用户一起传给 Service")
    void markRead() throws Exception {
        when(noticeService.markRead(15L, 901L)).thenReturn(true);

        mockMvc.perform(post("/api/notices/901/read").header("X-User-Id", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(noticeService).markRead(15L, 901L);
    }

    @Test
    @DisplayName("POST /api/admin/notices/broadcast：非 ADMIN 返回 20003，且不落库")
    void broadcast_forbidden() throws Exception {
        mockMvc.perform(post("/api/admin/notices/broadcast")
                        .header("X-User-Id", "15")
                        .header("X-User-Role", "PARTICIPANT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"维护通知\",\"content\":\"今晚维护\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(20003));

        org.mockito.Mockito.verify(noticeService, org.mockito.Mockito.never())
                .broadcast(any());
    }

    @Test
    @DisplayName("POST /api/admin/notices/broadcast：标题为空返回 10001，data 带字段级错误")
    void broadcast_paramInvalid() throws Exception {
        mockMvc.perform(post("/api/admin/notices/broadcast")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  \",\"content\":\"今晚维护\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.data[0].field").value("title"));
    }

    @Test
    @DisplayName("POST /api/admin/notices/broadcast：ADMIN 正常发布，返回新通知 id")
    void broadcast_ok() throws Exception {
        when(noticeService.broadcast(any())).thenReturn(902L);

        mockMvc.perform(post("/api/admin/notices/broadcast")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"维护通知\",\"content\":\"今晚 23:00 维护\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(902));
    }

    @Test
    @DisplayName("read-all：返回 changed 条数")
    void markAllRead() throws Exception {
        when(noticeService.markAllRead(anyLong())).thenReturn(3);

        mockMvc.perform(post("/api/notices/read-all").header("X-User-Id", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.changed").value(3));
    }
}
