package com.campus.event.module.event.vo;

import lombok.Data;

/**
 * 活动详情里的「我的报名」摘要，让前端把「立即报名」换成「查看我的票」。
 *
 * <p>只取最近一条有效报名（REGISTERED / CHECKED_IN）；已取消与已退票不算。
 */
@Data
public class MyRegistrationVO {

    private Long id;

    private Long sessionId;

    /** REGISTERED / CHECKED_IN 原样透出 */
    private String status;
}
