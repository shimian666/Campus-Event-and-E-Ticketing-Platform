package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待确认动作，前端据此渲染确认卡片（文档 14.4.1 的 pendingAction、14.6）。
 *
 * <p>detail 里是动作参数的可读快照（报名时是活动、场次、票种、金额），
 * 前端不解析参数本身，只展示；真正的执行参数在服务端存储里。
 */
@Data
@Schema(description = "待确认动作，前端据此渲染确认卡片")
public class PendingActionVO {

    @Schema(description = "待确认动作 ID", example = "act-20261220-0001")
    private String actionId;

    /** CREATE_REGISTRATION / CANCEL_REGISTRATION */
    @Schema(description = "动作类型，取值 CREATE_REGISTRATION / CANCEL_REGISTRATION", example = "CREATE_REGISTRATION")
    private String type;

    @Schema(description = "动作参数的可读摘要，用于确认卡片展示", example = "报名「2026 校园歌手大赛」决赛场普通票，金额 120.00 元")
    private String summary;

    @Schema(description = "动作参数的可读快照，如活动、场次、票种、金额，前端只展示不解析")
    private Object detail;

    @Schema(description = "动作过期时间，超时后不可确认", example = "2026-12-20 19:00:00")
    private LocalDateTime expiresAt;
}
