package com.campus.event.module.stat.vo;

import lombok.Data;

/**
 * 活动归属校验用的最小投影：只要 id、标题、组织者。
 *
 * <p>统计模块不 import 活动模块的 Entity（文档 13.1 的松耦合要求），
 * 需要判断「是不是本人活动」时只查这三列。
 */
@Data
public class EventBriefVO {

    private Long id;

    private String title;

    private Long organizerId;
}
