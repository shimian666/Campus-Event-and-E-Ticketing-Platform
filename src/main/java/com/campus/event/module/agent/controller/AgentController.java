package com.campus.event.module.agent.controller;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.Result;
import com.campus.event.module.agent.dto.AgentChatRequest;
import com.campus.event.module.agent.service.AgentChatService;
import com.campus.event.module.agent.vo.AgentActionResultVO;
import com.campus.event.module.agent.vo.AgentChatVO;
import com.campus.event.module.agent.vo.AgentSessionHistoryVO;
import com.campus.event.module.agent.vo.AgentToolInfoVO;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;

/**
 * 智能体接口，路径与文档 14.3 的 7 条一一对应。
 *
 * <p>三点约定：
 * <ul>
 *   <li>全部接口要求登录：{@code /api/agent} 不在 TokenInterceptor 的匿名白名单里，
 *       用户身份一律由 CurrentUser 取，接口不接收 userId；</li>
 *   <li>确认与放弃的 actionId 在路径里，归属由服务端存储比对，前端无法替别人执行；</li>
 *   <li>流式接口是 P2 的降级实现：一次性算出结果后按事件推送，不做逐字输出。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private static final Logger log = LoggerFactory.getLogger(AgentController.class);

    /** SSE 连接超时：模型单轮最长按 60 秒兜底，超过就让前端走重试 */
    private static final long STREAM_TIMEOUT_MS = 60_000L;

    private final AgentChatService agentChatService;

    public AgentController(AgentChatService agentChatService) {
        this.agentChatService = agentChatService;
    }

    /** 发送消息（文档 14.4.1）。 */
    @PostMapping("/chat")
    public Result<AgentChatVO> chat(@Valid @RequestBody AgentChatRequest request) {
        return Result.ok(agentChatService.chat(request));
    }

    /**
     * 流式返回（文档 14.4.2，P2）。
     *
     * <p>事件顺序固定：answer（回答正文）→ done（完整响应体，含 toolCalls 与 pendingAction）。
     * 校验失败时发 error 事件，其中是标准 Result 结构，前端按 code 处理即可。
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody AgentChatRequest request) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        try {
            AgentChatVO vo = agentChatService.chat(request);
            emitter.send(SseEmitter.event().name("answer").data(vo.getAnswer()));
            emitter.send(SseEmitter.event().name("done").data(vo));
            emitter.complete();
        } catch (BizException e) {
            sendError(emitter, e.getErrorCode(), e.getMessage());
        } catch (Exception e) {
            log.error("流式对话失败", e);
            sendError(emitter, ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.getMessage());
        }
        return emitter;
    }

    /** 确认并执行待确认动作（文档 14.4.2）。 */
    @PostMapping("/actions/{actionId}/confirm")
    public Result<AgentActionResultVO> confirm(@PathVariable String actionId) {
        AgentActionResultVO result = agentChatService.confirm(actionId);
        String message = "CREATE_REGISTRATION".equals(result.getType()) ? "报名成功" : "已取消报名";
        return Result.ok(result, message);
    }

    /** 放弃待确认动作（文档 14.6）：不写任何业务数据。 */
    @PostMapping("/actions/{actionId}/cancel")
    public Result<Void> cancelAction(@PathVariable String actionId) {
        agentChatService.cancelAction(actionId);
        return Result.ok(null, "已放弃该操作");
    }

    /** 会话历史（文档 14.3 第 5 条）。 */
    @GetMapping("/sessions/{sessionId}/messages")
    public Result<AgentSessionHistoryVO> history(@PathVariable String sessionId) {
        return Result.ok(agentChatService.history(sessionId));
    }

    /** 工具清单与参数说明（文档 14.3 第 6 条）。 */
    @GetMapping("/tools")
    public Result<List<AgentToolInfoVO>> tools() {
        return Result.ok(agentChatService.tools());
    }

    /** 清空会话上下文（文档 14.3 第 7 条）。 */
    @PostMapping("/sessions/{sessionId}/reset")
    public Result<Integer> reset(@PathVariable String sessionId) {
        return Result.ok(agentChatService.reset(sessionId), "会话上下文已清空");
    }

    private void sendError(SseEmitter emitter, ErrorCode errorCode, String message) {
        try {
            emitter.send(SseEmitter.event().name("error")
                    .data(Result.fail(errorCode, message)));
            emitter.complete();
        } catch (IOException | IllegalStateException e) {
            // 客户端已断开，无需再写任何东西；completeWithError 只用于服务端记录
            emitter.completeWithError(e);
        }
    }
}
