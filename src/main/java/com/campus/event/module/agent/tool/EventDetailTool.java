package com.campus.event.module.agent.tool;

import com.campus.event.common.exception.BizException;
import com.campus.event.module.agent.run.AgentToolRecorder;
import com.campus.event.module.event.service.EventService;
import com.campus.event.module.event.vo.AgentEventDetailVO;
import com.campus.event.module.session.service.SessionService;
import com.campus.event.module.session.vo.SessionVO;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 工具 2：getEventDetails（文档 14.5.2）。
 * 活动不存在或未发布时返回 found=false，由模型据实回答，不得编造。
 */
@Component
public class EventDetailTool {

    private final EventService eventService;
    private final SessionService sessionService;
    private final AgentToolRecorder recorder;

    public EventDetailTool(EventService eventService, SessionService sessionService, AgentToolRecorder recorder) {
        this.eventService = eventService;
        this.sessionService = sessionService;
        this.recorder = recorder;
    }

    @Tool(description = "根据活动 id（eventId，不是 sessionId）查询活动详情，包括所有场次、各场次的票种、"
            + "价格与剩余数量、参与须知。用户询问某场活动的具体安排、能不能退、几点入场时调用。")
    public Object getEventDetails(@ToolParam(description = "活动 id") Long eventId) {
        return recorder.call("getEventDetails",
                AgentToolRecorder.args("eventId", eventId),
                () -> resolve(eventId));
    }

    /**
     * 模型偶尔把会话里看到的 sessionId 当 eventId 传进来（实测发生过），
     * 查不到活动时用场次反查一次活动，避免把一个可回答的问题答成「没有找到」。
     */
    private AgentEventDetailVO resolve(Long eventId) {
        AgentEventDetailVO detail = eventService.getDetailForAgent(eventId);
        if (detail.isFound()) {
            return detail;
        }
        try {
            SessionVO session = sessionService.detail(eventId);
            if (session != null && session.getEventId() != null) {
                return eventService.getDetailForAgent(session.getEventId());
            }
        } catch (BizException ignored) {
            // 既不是活动也不是场次，保持「没有找到」的结论
        }
        return detail;
    }
}

