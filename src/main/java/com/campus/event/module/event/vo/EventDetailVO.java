package com.campus.event.module.event.vo;

import com.campus.event.module.event.enums.EventCategory;
import com.campus.event.module.event.enums.EventStatus;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动详情（文档 6.4.2），由 Service 组装：
 * 主表 + 组织者摘要 + 场次 + 票种余量 + 本人的有效报名。
 */
@Data
public class EventDetailVO {

    private Long id;

    private String title;

    private String coverUrl;

    private EventCategory category;

    /** 出参拆成数组，列表出参是逗号串，两处口径不同是有意的（文档示例） */
    private List<String> tags;

    private String summary;

    private String description;

    private String notice;

    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private EventStatus status;

    private OrganizerBriefVO organizer;

    private List<EventSessionVO> sessions;

    /** 未登录或没有有效报名时为 null */
    private MyRegistrationVO myRegistration;
}
