package com.campus.event.module.agent.vo;

import com.campus.event.module.agent.service.PendingAction;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 有副作用的工具（createRegistration / cancelRegistration）的返回体（文档 14.5.5）。
 *
 * <p>作用有两个：告诉模型「还没有写库，必须等用户确认」；
 * 让记录器把这条轨迹标成 PENDING_CONFIRM 并把 actionId 交给对话响应。
 */
@Data
@Schema(description = "有副作用工具的返回体，提示尚未写库、需等待用户确认")
public class PendingActionResultVO {

    @Schema(description = "是否待确认，恒为 true，表示尚未写库", example = "true")
    private boolean pending = true;

    @Schema(description = "待确认动作 ID，用于后续确认执行", example = "act-20261220-0001")
    private String actionId;

    /** CREATE_REGISTRATION / CANCEL_REGISTRATION */
    @Schema(description = "动作类型，取值 CREATE_REGISTRATION / CANCEL_REGISTRATION", example = "CREATE_REGISTRATION")
    private String type;

    @Schema(description = "动作参数的可读摘要，需向用户复述", example = "报名「2026 校园歌手大赛」决赛场普通票，金额 120.00 元")
    private String summary;

    @Schema(description = "动作有效期，单位秒，超时后不可确认", example = "120")
    private int expiresInSeconds;

    /** 固定指令，提示模型不得声称已完成，必须复述摘要并等待确认 */
    @Schema(description = "固定指令，要求模型复述摘要并等待确认、不得声称已完成", example = "请向用户展示上述摘要并等待确认，不要声称报名或取消已完成。")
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
