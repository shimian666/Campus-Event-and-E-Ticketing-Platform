package com.campus.event.module.agent.service;

import lombok.Getter;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 待确认动作的服务端存储结构（文档 14.6 的 agent:action:{id}）。
 *
 * <p>刻意不暴露 setter：一旦生成，只有过期与执行两条出路，
 * 不允许业务代码事后改写参数——否则「用户确认的就是他没看到的东西」。
 */
@Getter
public class PendingAction {

    private final String actionId;

    /** 动作归属人。确认时用它比对当前登录用户，不能只凭 actionId（猜中即越权） */
    private final Long userId;

    /** CREATE_REGISTRATION / CANCEL_REGISTRATION */
    private final String type;

    /** 真正执行时传给 Service 的参数 */
    private final Map<String, Object> params;

    /** 给用户看的摘要 */
    private final String summary;

    /** 给前端确认卡片看的可读快照 */
    private final Object detail;

    private final LocalDateTime createdAt;

    private final LocalDateTime expireAt;

    public PendingAction(String actionId, Long userId, String type, Map<String, Object> params,
                         String summary, Object detail, LocalDateTime createdAt, LocalDateTime expireAt) {
        this.actionId = actionId;
        this.userId = userId;
        this.type = type;
        this.params = params;
        this.summary = summary;
        this.detail = detail;
        this.createdAt = createdAt;
        this.expireAt = expireAt;
    }
}
