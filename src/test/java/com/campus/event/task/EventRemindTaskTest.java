package com.campus.event.task;

import com.campus.event.module.notice.service.NoticeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 定时任务的职责只有两件事：调用 Service、把异常关在本轮。
 * 这两点都不连库就能验证。
 */
class EventRemindTaskTest {

    @Test
    @DisplayName("正常路径：把发送条数交给 Service 统计，本类不做业务判断")
    void remindUpcoming_delegatesToService() {
        NoticeService noticeService = mock(NoticeService.class);
        when(noticeService.sendUpcomingReminders()).thenReturn(3);

        new EventRemindTask(noticeService).remindUpcoming();

        verify(noticeService).sendUpcomingReminders();
    }

    @Test
    @DisplayName("异常必须被吞掉：扫表失败不能把调度线程带走")
    void remindUpcoming_swallowsException() {
        NoticeService noticeService = mock(NoticeService.class);
        when(noticeService.sendUpcomingReminders()).thenThrow(new RuntimeException("db down"));

        assertDoesNotThrow(() -> new EventRemindTask(noticeService).remindUpcoming());
    }
}
