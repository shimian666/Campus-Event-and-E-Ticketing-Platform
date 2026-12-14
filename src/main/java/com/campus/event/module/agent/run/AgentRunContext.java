package com.campus.event.module.agent.run;

import com.campus.event.module.agent.vo.AgentToolCallVO;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * 一轮对话的运行上下文：只活在处理本次 /api/agent/chat 的线程里。
 *
 * <p>为什么不放在 Service 方法的返回值里层层传递：工具是由 Spring AI 回调的，
 * 调用栈不在我们的控制之下，ThreadLocal 是唯一不需要改动工具签名的收集方式。
 */
@Getter
public class AgentRunContext {

    private final List<AgentToolCallVO> toolCalls = new ArrayList<>();

    /** 本轮已发生的工具调用次数，用于单轮上限（文档 14.2：最多 5 次） */
    @Setter
    private int calls;

    /** createRegistration / cancelRegistration 生成的待确认动作 id */
    @Setter
    private String pendingActionId;

    /** 最近一条轨迹，供 attachCount 回填条数 */
    @Setter
    private AgentToolCallVO lastTrace;
}
