package com.campus.event.module.notice.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待发开场提醒的报名投影（文档 18.1 的 EventRemindTask）。
 *
 * <p>只取拼文案需要的列：活动与场次标题、开场时间、场地快照。
 * 不 JOIN 用户表——通知只按 user_id 写，文案里不出现姓名，
 * 也就没有脱敏问题。
 */
@Data
public class RemindTargetVO {

    private Long registrationId;

    private Long userId;

    private Long eventId;

    private String eventTitle;

    private String sessionTitle;

    private String venueName;

    private LocalDateTime startTime;
}
