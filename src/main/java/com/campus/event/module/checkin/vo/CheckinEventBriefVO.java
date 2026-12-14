package com.campus.event.module.checkin.vo;

import lombok.Data;

/**
 * 活动归属与标题，供 M8 做「ORGANIZER 本人 / CHECKER / ADMIN」判定与统计出参。
 */
@Data
public class CheckinEventBriefVO {

    private Long id;

    private String title;

    private Long organizerId;
}
