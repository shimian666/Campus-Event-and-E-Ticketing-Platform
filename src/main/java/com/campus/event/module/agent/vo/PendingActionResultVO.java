package com.campus.event.module.agent.vo;

import com.campus.event.module.agent.service.PendingAction;
import lombok.Data;

/**
 * 有副作用的工具（createRegistration / cancelRegistration）的返回体（文档 14.5.5）。
 *
 * <p>作用有两个：告诉模型「还没有写库，必须等用户确认」；
 * 让记录器把这条轨迹标成 PENDING_CONFIRM 并把 actionId 交给对话响应。
 */
@Data
public class PendingActionResultVO {

    private boolean pending = true;

    private String actionId;

    /** CREATE_REGISTRATION / CANCEL_REGISTRATION */
    private String type;

    private String summary;

    private int expiresInSeconds;

    /** 固定指令，提示模型不得声称已完成，必须复述摘要并等待确认 */
    private String instruction = "请向用户展示上述摘要并等待确认，不要声称报名或取消已完成。";

    public static PendingActionResultVO of(PendingAction action, int ttlSeconds) {
        PendingActionResultVO vo = new PendingActionResultVO();
        vo.setActionId(action.getActionId());
        vo.setType(action.getType());
        vo.setSummary(action.getSummary());
        vo.setExpiresInSeconds(ttlSeconds);
        return vo;
    }
}
