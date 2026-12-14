package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 确认执行的结果（文档 14.4.2）。
 *
 * <p>result 是业务返回体的原样携带：报名成功时含 registrationId / registrationNo /
 * ticketCode / status，取消成功时含取消结果；这样前端与演示脚本都能当场核对数据库。
 */
@Data
@Schema(description = "确认执行的结果，原样携带业务返回体")
public class AgentActionResultVO {

    @Schema(description = "待确认动作 ID", example = "act-20261220-0001")
    private String actionId;

    @Schema(description = "动作类型，取值 CREATE_REGISTRATION / CANCEL_REGISTRATION", example = "CREATE_REGISTRATION")
    private String type;

    @Schema(description = "业务返回体原样携带，报名成功时含报名 ID、单号、票码与状态")
    private Object result;
}
