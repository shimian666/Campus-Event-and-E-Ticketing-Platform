package com.campus.event.module.registration.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 智能体的「我的报名」条目（文档 14.5.4 的 items 元素）。
 *
 * <p>conflict 与 conflictWith 由服务端算：让模型自己比较区间既容易错，
 * 也没法在确认摘要里给出确定结论（文档 14.5.4 末尾）。
 */
@Data
public class AgentRegistrationVO {

    private Long registrationId;

    private String registrationNo;

    private Long eventId;

    private String eventTitle;

    private Long sessionId;

    private String sessionTitle;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String status;

    /** 与清单内其他报名时间重叠 */
    private boolean conflict;

    /** 与之冲突的报名 id，便于模型点名说明 */
    private List<Long> conflictWith = new ArrayList<>();
}
