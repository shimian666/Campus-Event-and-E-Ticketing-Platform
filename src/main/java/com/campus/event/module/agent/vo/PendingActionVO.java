package com.campus.event.module.agent.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待确认动作，前端据此渲染确认卡片（文档 14.4.1 的 pendingAction、14.6）。
 *
 * <p>detail 里是动作参数的可读快照（报名时是活动、场次、票种、金额），
 * 前端不解析参数本身，只展示；真正的执行参数在服务端存储里。
 */
@Data
public class PendingActionVO {

    private String actionId;

    /** CREATE_REGISTRATION / CANCEL_REGISTRATION */
    private String type;

    private String summary;

    private Object detail;

    private LocalDateTime expiresAt;
}
