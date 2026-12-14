package com.campus.event.module.notice.mapper;

import com.campus.event.module.notice.dto.ReminderTargetRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 开场提醒的扫描查询（M9 定时任务专用，SQL 见 resources/mapper/notice/ReminderScanMapper.xml）。
 * <p>
 * 为什么不塞进 {@link NoticeMapper}：那个类的约定是「只碰 notice 一张表」，
 * 而这里必须 JOIN registration / event_session / event_info 才能判断「谁该被提醒」。
 * 单开一个 Mapper 把这个例外隔离在一处，比在一个通用 Mapper 里开口子更可控。
 * <p>
 * <b>本 Mapper 只有 SELECT</b>：扫描是只读的，写入统一走 {@code NoticeService.send()}，
 * 保证「通知怎么落库」只有一条路径。
 */
@Mapper
public interface ReminderScanMapper {

    /**
     * 查出需要发开场提醒的报名。
     * <p>
     * 四个筛选条件缺一不可：
     * <ol>
     *   <li><b>报名有效</b>：{@code status = 'REGISTERED'}——已签到的不必再提醒，已取消的更不该打扰；</li>
     *   <li><b>场次未开始且在窗口内</b>：{@code now < start_time <= until}，已经开场的再提醒没有意义；</li>
     *   <li><b>活动正常</b>：{@code PUBLISHED}，被取消的活动应该走 EVENT_CHANGED 而不是「即将开始」；</li>
     *   <li><b>尚未提醒过</b>：NOT EXISTS 子查询，见 XML 里对去重维度的说明。</li>
     * </ol>
     *
     * @param now      当前时间（由 Service 传入，便于测试固定时钟）
     * @param until    窗口上界 = now + 提前小时数
     * @param windowHours 提前小时数，用于判断「已存在的提醒是否落在本场次的窗口内」
     * @param limit    单轮上限，防止一次捞太多把事务拖长
     */
    List<ReminderTargetRow> selectPendingReminders(@Param("now") LocalDateTime now,
                                                   @Param("until") LocalDateTime until,
                                                   @Param("windowHours") int windowHours,
                                                   @Param("limit") int limit);
}
