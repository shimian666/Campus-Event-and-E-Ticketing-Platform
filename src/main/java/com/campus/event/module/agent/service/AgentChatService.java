package com.campus.event.module.agent.service;

import com.campus.event.module.agent.dto.AgentChatRequest;
import com.campus.event.module.agent.vo.AgentActionResultVO;
import com.campus.event.module.agent.vo.AgentChatVO;
import com.campus.event.module.agent.vo.AgentSessionHistoryVO;
import com.campus.event.module.agent.vo.AgentToolInfoVO;

import java.util.List;

/**
 * M11 智能体（文档第 14 章）。
 *
 * <p>本服务是唯一持有 ChatClient 的地方：工具类只调业务 Service，
 * 对话服务只负责「拼上下文 → 让模型选工具 → 收集轨迹 → 落留痕」。
 */
public interface AgentChatService {

    /**
     * 发送一条消息，返回回答、工具轨迹与待确认动作。
     *
     * @throws com.campus.event.common.exception.BizException 20001 未登录、10001 参数非法、80001 模型不可用
     */
    AgentChatVO chat(AgentChatRequest request);

    /**
     * 确认并执行待确认动作。会重新走一遍业务校验，不复用摘要时的判断结果。
     *
     * @throws com.campus.event.common.exception.BizException 80003 已过期、20003 越权、以及业务侧的全部错误码
     */
    AgentActionResultVO confirm(String actionId);

    /**
     * 放弃待确认动作，不写任何业务数据。
     *
     * @throws com.campus.event.common.exception.BizException 80003 / 20003
     */
    void cancelAction(String actionId);

    /** 会话历史，按消息顺序返回 USER / ASSISTANT 交替的列表。 */
    AgentSessionHistoryVO history(String sessionId);

    /** 清空某会话的上下文，返回删除的轮数。 */
    int reset(String sessionId);

    /** 工具清单与参数说明，供演示与调试（文档 14.2 的「工具清单自省」）。 */
    List<AgentToolInfoVO> tools();
}
