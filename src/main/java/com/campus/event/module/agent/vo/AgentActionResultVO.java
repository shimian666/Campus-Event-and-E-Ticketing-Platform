package com.campus.event.module.agent.vo;

import lombok.Data;

/**
 * 确认执行的结果（文档 14.4.2）。
 *
 * <p>result 是业务返回体的原样携带：报名成功时含 registrationId / registrationNo /
 * ticketCode / status，取消成功时含取消结果；这样前端与演示脚本都能当场核对数据库。
 */
@Data
public class AgentActionResultVO {

    private String actionId;

    private String type;

    private Object result;
}
