package com.campus.event.task;

import com.campus.event.module.notice.service.NoticeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 开场提醒任务（文档 18.1 的 EventRemindTask）。
 *
 * <p>每天 09:00 扫一遍 24 小时内开场的报名，写 EVENT_REMINDER 通知。
 * 放一早上跑而不是每 5 分钟跑：提醒是「提前一天」的语义，跑得越勤只是把同一条提醒写得更早，
 * 反而让 24 小时的窗口失去意义。
 *
 * <p>幂等靠 SQL 里的 NOT EXISTS 保证（文档 18.1），任务本身不做去重判断——
 * 手工触发与定时触发走同一条路径，重复执行不会多发。
 *
 * <p>任务只调 Service，不写 SQL、不自己开事务（文档 2.4.1 task 层约定）。
 */
@Component
public class EventRemindTask {

    private static final Logger log = LoggerFactory.getLogger(EventRemindTask.class);

    private final NoticeService noticeService;

    public EventRemindTask(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @Scheduled(cron = "0 0 9 * * ?")
    public void remindUpcomingSessions() {
        long start = System.currentTimeMillis();
        int sent = noticeService.sendStartReminders();
        log.info("开场提醒完成，写入 {} 条，耗时 {} ms", sent, System.currentTimeMillis() - start);
    }
}
