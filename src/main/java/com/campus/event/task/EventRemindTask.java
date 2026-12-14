package com.campus.event.task;

import com.campus.event.module.notice.service.NoticeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 开场提醒（文档 12.5 / 附录 D：每天 09:00 扫 24 小时内开场的报名并发通知）。
 * <p>
 * 三个设计点：
 * <ol>
 *   <li><b>每天一次而不是每分钟</b>：提醒是「明天要开场了」这种提前量很大的消息，
 *       一天一次足够；跑得越勤，重复发送的风险越大。09:00 是学生看手机最集中的时段。</li>
 *   <li><b>可关闭</b>：{@code notice.remind-task.enabled=false} 时整个 Bean 不注册。
 *       本地演示想手工触发 {@code sendUpcomingReminders()} 时，不会被定时器抢先发掉。</li>
 *   <li><b>异常全部吃掉只记日志</b>：一次扫表失败不能让调度线程死掉；
 *       每天只有一次机会，所以日志里必须带上失败原因，方便手动补跑。</li>
 * </ol>
 * 扫描与发送都在 {@link NoticeService#sendUpcomingReminders()}，本类只负责触发与日志
 * （文档 3.5：task 层不直接写 SQL）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "notice.remind-task", name = "enabled", matchIfMissing = true)
public class EventRemindTask {

    private final NoticeService noticeService;

    /**
     * 默认每天 09:00。cron 写成配置项，答辩演示时想改成「每分钟」验证效果不必改代码。
     * <p>
     * 去重靠 SQL 里的 NOT EXISTS（见 ReminderScanMapper.xml），所以即使手动多触发几次，
     * 同一场次同一用户也只会收到一条提醒。
     */
    @Scheduled(cron = "${notice.remind-task.cron:0 0 9 * * ?}")
    public void remindUpcoming() {
        try {
            int sent = noticeService.sendUpcomingReminders();
            if (sent > 0) {
                log.info("开场提醒任务完成，本次发送 {} 条", sent);
            }
        } catch (Exception e) {
            log.error("开场提醒任务执行失败，请检查后手动补跑", e);
        }
    }
}
