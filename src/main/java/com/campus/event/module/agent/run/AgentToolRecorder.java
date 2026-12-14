package com.campus.event.module.agent.run;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.config.AgentProperties;
import com.campus.event.module.agent.vo.AgentToolCallVO;
import com.campus.event.module.agent.vo.PendingActionResultVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 工具调用的统一包装：计时、留痕、失败转结构化错误。
 *
 * <p>三个职责必须集中在一处，否则六个工具各写一遍一定写歪：
 * <ul>
 *   <li>业务异常不能抛给 Spring AI——抛出去模型只会收到一句看不懂的异常文本，
 *       这里转成 {"error":"ALREADY_REGISTERED","message":"你已报名该场次"}，
 *       模型才能原样告知用户（B5、文档 14.10）；</li>
 *   <li>有副作用的工具返回 {@link PendingActionResultVO} 时把轨迹标成 PENDING_CONFIRM
 *       并记下 actionId，对话响应据此回填 pendingAction；</li>
 *   <li>单轮调用次数上限：超过后直接返回错误体，而不是继续放大延迟与费用。</li>
 * </ul>
 */
@Component
public class AgentToolRecorder {

    private static final Logger log = LoggerFactory.getLogger(AgentToolRecorder.class);

    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_PENDING = "PENDING_CONFIRM";
    public static final String STATUS_FAILED = "FAILED";

    private static final ThreadLocal<AgentRunContext> HOLDER = new ThreadLocal<>();

    private final AgentProperties properties;

    public AgentToolRecorder(AgentProperties properties) {
        this.properties = properties;
    }

    public AgentRunContext begin() {
        AgentRunContext context = new AgentRunContext();
        HOLDER.set(context);
        return context;
    }

    /** 必须在 finally 里调用：Tomcat 线程复用，不清会把上一轮的轨迹带进下一轮。 */
    public void end() {
        HOLDER.remove();
    }

    /**
     * 执行一次工具调用并记录轨迹。工具方法一律返回 Object，
     * 失败时返回的错误 Map 就是模型看到的内容。
     */
    @SuppressWarnings("unchecked")
    public <T> T call(String name, Map<String, Object> args, Supplier<T> supplier) {
        AgentRunContext context = HOLDER.get();
        if (context == null) {
            // 没有运行上下文（例如单测直接调工具）时退化为纯执行，不记录
            return supplier.get();
        }

        long start = System.nanoTime();
        if (context.getCalls() >= properties.getMaxToolCalls()) {
            AgentToolCallVO trace = trace(name, args, STATUS_FAILED, null, "TOOL_CALL_LIMIT");
            trace.setLatencyMs(elapsedMillis(start));
            record(context, trace);
            return (T) errorBody("TOOL_CALL_LIMIT",
                    "本轮工具调用已达上限（" + properties.getMaxToolCalls() + " 次），请直接基于已有结果回答");
        }
        context.setCalls(context.getCalls() + 1);

        try {
            T result = supplier.get();
            AgentToolCallVO trace = trace(name, args, STATUS_SUCCESS, null, null);
            if (result instanceof PendingActionResultVO pending) {
                trace.setStatus(STATUS_PENDING);
                context.setPendingActionId(pending.getActionId());
            }
            trace.setLatencyMs(elapsedMillis(start));
            record(context, trace);
            return result;
        } catch (BizException e) {
            String code = e.getErrorCode().name();
            AgentToolCallVO trace = trace(name, args, STATUS_FAILED, null, code);
            trace.setLatencyMs(elapsedMillis(start));
            record(context, trace);
            return (T) errorBody(code, e.getMessage());
        } catch (Exception e) {
            log.warn("工具 {} 执行异常", name, e);
            AgentToolCallVO trace = trace(name, args, STATUS_FAILED, null, ErrorCode.TOOL_EXEC_FAILED.name());
            trace.setLatencyMs(elapsedMillis(start));
            record(context, trace);
            return (T) errorBody(ErrorCode.TOOL_EXEC_FAILED.name(), ErrorCode.TOOL_EXEC_FAILED.getMessage());
        }
    }

    /** 列表类工具在返回后回填条数，供前端与答辩时展示「查到了几条」。 */
    public void attachCount(int count) {
        AgentRunContext context = HOLDER.get();
        if (context != null && context.getLastTrace() != null) {
            context.getLastTrace().setResultCount(count);
        }
    }

    /**
     * 参数表构造：按「键, 值, 键, 值」传入，值为 null 的键跳过。
     * 记录轨迹用，不参与业务判断。
     */
    public static Map<String, Object> args(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            Object value = pairs[i + 1];
            if (value != null) {
                map.put(String.valueOf(pairs[i]), value);
            }
        }
        return map;
    }

    private void record(AgentRunContext context, AgentToolCallVO trace) {
        context.getToolCalls().add(trace);
        context.setLastTrace(trace);
    }

    private AgentToolCallVO trace(String name, Map<String, Object> args, String status, Integer count, String error) {
        AgentToolCallVO trace = new AgentToolCallVO();
        trace.setName(name);
        trace.setArguments(args);
        trace.setStatus(status);
        trace.setResultCount(count);
        trace.setError(error);
        return trace;
    }

    private Map<String, Object> errorBody(String error, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", error);
        body.put("message", message);
        return body;
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }
}
