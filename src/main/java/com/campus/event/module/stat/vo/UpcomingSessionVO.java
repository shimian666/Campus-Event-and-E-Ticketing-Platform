package com.campus.event.module.stat.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 组织者概览里的待开始场次（文档 13.6：start_time &gt; NOW() 且 status=OPEN，按开始时间升序取前 5）。
 */
@Data
public class UpcomingSessionVO {

    private Long sessionId;

    private String eventTitle;

    private String title;

    private LocalDateTime startTime;

    private int booked;

    private int capacity;
}
