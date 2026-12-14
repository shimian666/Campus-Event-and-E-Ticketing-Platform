package com.campus.event.module.notice.service;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.notice.dto.BroadcastNoticeReq;
import com.campus.event.module.notice.dto.NoticeQueryReq;
import com.campus.event.module.notice.entity.Notice;
import com.campus.event.module.notice.enums.NoticeType;
import com.campus.event.module.notice.mapper.NoticeMapper;
import com.campus.event.module.notice.service.impl.NoticeServiceImpl;
import com.campus.event.module.notice.vo.NoticeVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M9 Service 逻辑测试（不连数据库）。
 * <p>
 * 覆盖三个最容易写错的分支：分页归一化、影响 0 行的语义、通知失败不能影响主流程。
 */
@ExtendWith(MockitoExtension.class)
class NoticeServiceImplTest {

    @Mock
    private NoticeMapper noticeMapper;

    @InjectMocks
    private NoticeServiceImpl noticeService;

    @Test
    @DisplayName("列表：total 为 0 时不查明细，返回空分页")
    void myNotices_emptyWhenNoTotal() {
        NoticeQueryReq req = new NoticeQueryReq();
        when(noticeMapper.countByUser(15L, null, null)).thenReturn(0L);

        PageResult<NoticeVO> result = noticeService.myNotices(15L, req);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
        // total=0 还去查一次明细纯属浪费一次往返
        verify(noticeMapper, never()).selectPageByUser(anyLong(), any(), any(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("列表：size 超过 100 按 100 处理，page 小于 1 按 1 处理（文档 3.3）")
    void myNotices_clampPageAndSize() {
        NoticeQueryReq req = new NoticeQueryReq();
        req.setPage(0);
        req.setSize(500);

        Notice row = new Notice();
        row.setId(1L);
        row.setType("REGISTER_SUCCESS");
        row.setReadFlag(0);
        row.setCreatedAt(LocalDateTime.of(2026, 12, 13, 20, 40, 12));

        when(noticeMapper.countByUser(15L, null, null)).thenReturn(1L);
        when(noticeMapper.selectPageByUser(eq(15L), isNull(), isNull(), eq(0), eq(100)))
                .thenReturn(List.of(row));

        PageResult<NoticeVO> result = noticeService.myNotices(15L, req);

        assertEquals(1, result.getPage());
        assertEquals(100, result.getSize());
        assertEquals(1, result.getPages());
        // 出参时间必须是 yyyy-MM-dd HH:mm:ss 字符串（文档 3.7）
        assertEquals("2026-12-13 20:40:12", result.getRecords().get(0).getCreatedAt());
    }

    @Test
    @DisplayName("列表：类型非法直接 10001，不做模糊匹配")
    void myNotices_invalidType() {
        NoticeQueryReq req = new NoticeQueryReq();
        req.setType("SYSTEM");

        BizException e = assertThrows(BizException.class, () -> noticeService.myNotices(15L, req));
        assertEquals(ErrorCode.PARAM_INVALID.getCode(), e.getCode());
    }

    @Test
    @DisplayName("标记已读：影响 0 行返回 10003（不存在或不是我的）")
    void markRead_notFound() {
        when(noticeMapper.markRead(901L, 15L)).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> noticeService.markRead(15L, 901L));
        assertEquals(ErrorCode.RESOURCE_NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    @DisplayName("send：Mapper 抛异常时必须被吞掉，不能影响报名/支付主流程")
    void send_swallowsException() {
        when(noticeMapper.insert(any(Notice.class))).thenThrow(new RuntimeException("db down"));

        assertDoesNotThrow(() -> noticeService.send(15L, 21L, NoticeType.REGISTER_SUCCESS, "报名成功", "内容"));
    }

    @Test
    @DisplayName("广播：user_id 落 NULL、默认类型 EVENT_CHANGED")
    void broadcast_userIdNull() {
        BroadcastNoticeReq req = new BroadcastNoticeReq();
        req.setTitle("系统维护通知");
        req.setContent("今晚 23:00 维护");

        when(noticeMapper.insert(any(Notice.class))).thenAnswer(invocation -> {
            Notice notice = invocation.getArgument(0);
            notice.setId(902L);
            return 1;
        });

        Long id = noticeService.broadcast(req);

        ArgumentCaptor<Notice> captor = ArgumentCaptor.forClass(Notice.class);
        verify(noticeMapper).insert(captor.capture());
        Notice saved = captor.getValue();
        assertNull(saved.getUserId(), "广播必须是 NULL，否则只有一个人能看到");
        assertEquals("EVENT_CHANGED", saved.getType());
        assertEquals(0, saved.getReadFlag());
        assertEquals(902L, id);
        assertTrue(saved.getTitle().length() <= 100);
    }
}
