package com.campus.event.module.agent.service.impl;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.config.AgentProperties;
import com.campus.event.module.agent.dto.AgentChatRequest;
import com.campus.event.module.agent.entity.AgentChatLog;
import com.campus.event.module.agent.mapper.AgentChatLogMapper;
import com.campus.event.module.agent.run.AgentRunContext;
import com.campus.event.module.agent.run.AgentToolRecorder;
import com.campus.event.module.agent.service.AgentChatService;
import com.campus.event.module.agent.service.PendingAction;
import com.campus.event.module.agent.service.PendingActionStore;
import com.campus.event.module.agent.tool.AvailabilityTool;
import com.campus.event.module.agent.tool.CancelRegistrationTool;
import com.campus.event.module.agent.tool.CreateRegistrationTool;
import com.campus.event.module.agent.tool.EventDetailTool;
import com.campus.event.module.agent.tool.MyRegistrationsTool;
import com.campus.event.module.agent.tool.SearchEventsTool;
import com.campus.event.module.agent.vo.AgentActionResultVO;
import com.campus.event.module.agent.vo.AgentChatVO;
import com.campus.event.module.agent.vo.AgentMessageVO;
import com.campus.event.module.agent.vo.AgentSessionHistoryVO;
import com.campus.event.module.agent.vo.AgentToolCallVO;
import com.campus.event.module.agent.vo.AgentToolInfoVO;
import com.campus.event.module.agent.vo.AgentUsageVO;
import com.campus.event.module.agent.vo.PendingActionVO;
import com.campus.event.module.registration.dto.RegistrationCreateRequest;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.RegistrationCreatedVO;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 智能体对话实现（文档第 14 章）。
 *
 * <p>四件事按顺序做，任何一步失败都不写脏数据：
 * <ol>
 *   <li>取当前用户与该会话最近若干轮历史，作为模型上下文；</li>
 *   <li>带 6 个工具调用一次 ChatClient，工具内部由 {@link AgentToolRecorder} 记录轨迹；</li>
 *   <li>把 answer / 工具轨迹 / 待确认动作组装成响应；</li>
 *   <li>写 ai_chat_log 留痕（问题与回答脱敏、工具链截断 1000 字）。</li>
 * </ol>
 *
 * <p>AI 对话本身不包业务事务（文档 18.4）：工具调用各自独立提交，
 * 报名写库发生在确认接口里。
 */
@Service
public class AgentChatServiceImpl implements AgentChatService {

    private static final Logger log = LoggerFactory.getLogger(AgentChatServiceImpl.class);

    /** 留痕里工具链的字符上限，与 ai_chat_log.tool_calls 的 VARCHAR(1000) 一致 */
    private static final int TOOL_CALLS_MAX = 1000;

    /** 与 application.yaml 里 api-key 的缺省值一致：等于它说明没配 DEEPSEEK_API_KEY */
    private static final String API_KEY_PLACEHOLDER = "sk-not-configured";

    /** 历史回看条数上限，超出部分不返回（前端只需要最近一段对话） */
    private static final int HISTORY_MAX_TURNS = 100;

    /** 手机号：11 位，落库前保留前 3 后 4（文档 14.9） */
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(1[3-9]\\d{9})(?!\\d)");

    /** 身份证号：18 位，落库前保留前 3 后 4 */
    private static final Pattern ID_CARD = Pattern.compile("(?<!\\d)(\\d{14}\\d{3}[0-9Xx])(?!\\d)");

    /** 与 LocalDate.getDayOfWeek().getValue() 的下标对齐（1 = 周一） */
    private static final String[] WEEKDAYS = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    private final ChatClient chatClient;
    private final String systemPrompt;
    private final Object[] toolObjects;

    private final AgentChatLogMapper chatLogMapper;
    private final AgentToolRecorder recorder;
    private final PendingActionStore pendingActionStore;
    private final RegistrationService registrationService;
    private final AgentProperties properties;

    public AgentChatServiceImpl(ObjectProvider<ChatClient.Builder> chatClientBuilder,
                                AgentChatLogMapper chatLogMapper,
                                AgentToolRecorder recorder,
                                PendingActionStore pendingActionStore,
                                RegistrationService registrationService,
                                AgentProperties properties,
                                SearchEventsTool searchEventsTool,
                                EventDetailTool eventDetailTool,
                                AvailabilityTool availabilityTool,
                                MyRegistrationsTool myRegistrationsTool,
                                CreateRegistrationTool createRegistrationTool,
                                CancelRegistrationTool cancelRegistrationTool,
                                @Value("classpath:prompt/system-prompt.md") Resource systemPromptResource,
                                @Value("${spring.ai.deepseek.api-key:}") String apiKey) {
        ChatClient.Builder builder = chatClientBuilder.getIfAvailable();
        // 没配密钥时 chatClient 置空：应用照常启动，只有 /api/agent/chat 返回 80001，
        // 其他模块不受影响（文档 14.10 的降级要求）。
        // 判断放在这里而不是靠 builder 判空：Spring AI 2.1.0 的 DeepSeek 自动配置遇到空 api-key
        // 会直接 Assert 失败导致整个容器起不来，所以 yaml 用占位值让它装配成功，真正的开关是本行。
        this.chatClient = builder == null || !StringUtils.hasText(apiKey) || API_KEY_PLACEHOLDER.equals(apiKey)
                ? null : builder.build();
        this.systemPrompt = readPrompt(systemPromptResource);
        this.toolObjects = new Object[]{searchEventsTool, eventDetailTool, availabilityTool,
                myRegistrationsTool, createRegistrationTool, cancelRegistrationTool};
        this.chatLogMapper = chatLogMapper;
        this.recorder = recorder;
        this.pendingActionStore = pendingActionStore;
        this.registrationService = registrationService;
        this.properties = properties;
    }

    @Override
    public AgentChatVO chat(AgentChatRequest request) {
        LoginUser user = CurrentUser.require();
        if (chatClient == null) {
            throw new BizException(ErrorCode.AGENT_ERROR,
                    "智能体未配置模型密钥（DEEPSEEK_API_KEY），暂时不可用");
        }

        long start = System.currentTimeMillis();
        AgentRunContext context = recorder.begin();
        try {
            ChatResponse response = chatClient.prompt()
                    .system(systemText(request.getContext()))
                    .messages(loadHistory(user.id(), request.getSessionId()))
                    .user(request.getMessage())
                    .tools(toolObjects)
                    .call()
                    .chatResponse();

            long latency = System.currentTimeMillis() - start;
            String answer = extractAnswer(response);
            if (answer.isBlank()) {
                throw new BizException(ErrorCode.AGENT_ERROR);
            }

            writeLog(user.id(), request.getSessionId(), request.getMessage(), answer, context, latency);
            return buildResponse(request.getSessionId(), answer, context, response, latency);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            // 超时、网络、额度等一律收敛成 80001，前端提示稍后再试（文档 14.10）
            log.error("智能体调用失败 sessionId={}", request.getSessionId(), e);
            throw new BizException(ErrorCode.AGENT_ERROR);
        } finally {
            recorder.end();
        }
    }

    @Override
    public AgentActionResultVO confirm(String actionId) {
        LoginUser user = CurrentUser.require();
        PendingAction action = pendingActionStore.consume(actionId, user.id());

        Object result;
        switch (action.getType()) {
            case "CREATE_REGISTRATION" -> {
                RegistrationCreateRequest create = new RegistrationCreateRequest();
                create.setSessionId(toLong(action.getParams().get("sessionId")));
                create.setTicketTypeId(toLong(action.getParams().get("ticketTypeId")));
                // 幂等键由 actionId 派生：同一动作重复确认也只会产生一条报名
                RegistrationCreatedVO created = registrationService.create(create, "agent-" + actionId);
                // 响应字段按文档 14.4.2 的示例裁剪，前端不必再从票夹里二次查询
                result = Map.of(
                        "registrationId", created.getId(),
                        "registrationNo", created.getRegistrationNo(),
                        "ticketCode", created.getTicketCode(),
                        "status", created.getStatus());
            }
            case "CANCEL_REGISTRATION" ->
                    result = registrationService.cancel(toLong(action.getParams().get("registrationId")));
            default -> throw new BizException(ErrorCode.PARAM_INVALID, "未知的待确认动作类型");
        }

        AgentActionResultVO vo = new AgentActionResultVO();
        vo.setActionId(actionId);
        vo.setType(action.getType());
        vo.setResult(result);
        return vo;
    }

    @Override
    public void cancelAction(String actionId) {
        pendingActionStore.discard(actionId, CurrentUser.id());
    }

    @Override
    public AgentSessionHistoryVO history(String sessionId) {
        Long userId = CurrentUser.id();
        List<AgentChatLog> logs = chatLogMapper.selectRecent(userId, normalizeSessionId(sessionId), HISTORY_MAX_TURNS);

        List<AgentMessageVO> messages = new ArrayList<>(logs.size() * 2);
        for (AgentChatLog entry : logs) {
            if (entry.getQuestion() != null && !entry.getQuestion().isBlank()) {
                messages.add(AgentMessageVO.of("USER", entry.getQuestion(), null, entry.getCreatedAt()));
            }
            if (entry.getAnswer() != null && !entry.getAnswer().isBlank()) {
                messages.add(AgentMessageVO.of("ASSISTANT", entry.getAnswer(),
                        entry.getToolCalls(), entry.getCreatedAt()));
            }
        }

        AgentSessionHistoryVO vo = new AgentSessionHistoryVO();
        vo.setSessionId(sessionId);
        vo.setMessages(messages);
        return vo;
    }

    @Override
    public int reset(String sessionId) {
        return chatLogMapper.deleteBySession(CurrentUser.id(), normalizeSessionId(sessionId));
    }

    @Override
    public List<AgentToolInfoVO> tools() {
        ToolCallback[] callbacks = ToolCallbacks.from(toolObjects);
        List<AgentToolInfoVO> list = new ArrayList<>(callbacks.length);
        for (ToolCallback callback : callbacks) {
            AgentToolInfoVO vo = new AgentToolInfoVO();
            vo.setName(callback.getToolDefinition().name());
            vo.setDescription(callback.getToolDefinition().description());
            vo.setParameters(callback.getToolDefinition().inputSchema());
            list.add(vo);
        }
        return list;
    }

    // ---------- 上下文与响应 ----------

    /**
     * 历史消息直接由 ai_chat_log 还原：一行一轮，question 当 user、answer 当 assistant。
     * 不引入 ChatMemory，避免「内存里有、数据库里没有」的两套事实。
     */
    private List<Message> loadHistory(Long userId, String sessionId) {
        List<AgentChatLog> logs = chatLogMapper.selectRecent(userId, sessionId, properties.getMaxHistoryTurns());
        List<Message> messages = new ArrayList<>(logs.size() * 2);
        for (AgentChatLog entry : logs) {
            if (entry.getQuestion() != null && !entry.getQuestion().isBlank()) {
                messages.add(new UserMessage(entry.getQuestion()));
            }
            if (entry.getAnswer() != null && !entry.getAnswer().isBlank()) {
                messages.add(new AssistantMessage(entry.getAnswer()));
            }
        }
        return messages;
    }

    /**
     * 页面上下文拼在系统提示词末尾：它只影响「这场」这类指代的理解，不参与业务判断。
     *
     * <p>今天的日期必须由服务端给出：模型不知道「今天」，会把这周四算成去年
     * （实测过一次 dateFrom=2025-01-01），相对时间的换算就全错。
     */
    private String systemText(java.util.Map<String, Object> context) {
        LocalDate today = LocalDate.now();
        StringBuilder builder = new StringBuilder(systemPrompt)
                .append("\n\n【当前时间】今天是 ").append(today)
                .append("（").append(WEEKDAYS[today.getDayOfWeek().getValue() - 1]).append("）。")
                .append("用户说「这周四」「明天晚上」时，据此换算成 yyyy-MM-dd 再传给工具。\n");
        if (context != null && !context.isEmpty()) {
            builder.append("\n【当前页面上下文】\n");
            context.forEach((key, value) -> builder.append("- ").append(key).append(": ").append(value).append('\n'));
        }
        return builder.toString();
    }

    private String extractAnswer(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return "";
        }
        String text = response.getResult().getOutput().getText();
        return text == null ? "" : text.trim();
    }

    private AgentChatVO buildResponse(String sessionId, String answer, AgentRunContext context,
                                      ChatResponse response, long latency) {
        AgentChatVO vo = new AgentChatVO();
        vo.setSessionId(sessionId);
        vo.setAnswer(answer);
        vo.setToolCalls(new ArrayList<>(context.getToolCalls()));
        vo.setPendingAction(pendingActionOf(context.getPendingActionId()));

        AgentUsageVO usage = new AgentUsageVO();
        usage.setLatencyMs(latency);
        Usage nativeUsage = response == null || response.getMetadata() == null
                ? null : response.getMetadata().getUsage();
        if (nativeUsage != null) {
            usage.setPromptTokens(nativeUsage.getPromptTokens());
            usage.setCompletionTokens(nativeUsage.getCompletionTokens());
        }
        vo.setUsage(usage);
        return vo;
    }

    private PendingActionVO pendingActionOf(String actionId) {
        PendingAction action = pendingActionStore.find(actionId);
        if (action == null) {
            return null;
        }
        PendingActionVO vo = new PendingActionVO();
        vo.setActionId(action.getActionId());
        vo.setType(action.getType());
        vo.setSummary(action.getSummary());
        vo.setDetail(action.getDetail());
        vo.setExpiresAt(action.getExpireAt());
        return vo;
    }

    // ---------- 留痕（文档 14.9） ----------

    private void writeLog(Long userId, String sessionId, String question, String answer,
                          AgentRunContext context, long latency) {
        AgentChatLog entry = new AgentChatLog();
        entry.setUserId(userId);
        entry.setSessionId(sessionId);
        entry.setQuestion(mask(question));
        entry.setAnswer(mask(answer));
        entry.setToolCalls(toolCallsText(context));
        entry.setLatencyMs((int) Math.min(latency, Integer.MAX_VALUE));
        try {
            chatLogMapper.insert(entry);
        } catch (RuntimeException e) {
            // 留痕失败不能把已经拿到的回答丢掉：用户该看到的内容优先
            log.warn("写 ai_chat_log 失败 sessionId={}", sessionId, e);
        }
    }

    private String toolCallsText(AgentRunContext context) {
        StringBuilder builder = new StringBuilder();
        for (AgentToolCallVO trace : context.getToolCalls()) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(trace.getName()).append('(').append(trace.getArguments()).append(')')
                    .append('=').append(trace.getStatus());
            if (trace.getError() != null) {
                builder.append('(').append(trace.getError()).append(')');
            }
        }
        String text = builder.toString();
        return text.length() > TOOL_CALLS_MAX ? text.substring(0, TOOL_CALLS_MAX) + "..." : text;
    }

    /** 手机号与身份证号保留前 3 后 4，其余打码（文档 14.9）。 */
    private String mask(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String masked = maskNumber(ID_CARD, text, 3, 4);
        return maskNumber(PHONE, masked, 3, 4);
    }

    private String maskNumber(Pattern pattern, String text, int keepHead, int keepTail) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            String value = matcher.group(1);
            String replacement = value.substring(0, keepHead) + "*".repeat(value.length() - keepHead - keepTail)
                    + value.substring(value.length() - keepTail);
            matcher.appendReplacement(builder, replacement);
        }
        matcher.appendTail(builder);
        return builder.toString();
    }

    // ---------- 工具 ----------

    private String readPrompt(Resource resource) {
        try {
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("读取系统提示词失败：prompt/system-prompt.md", e);
        }
    }

    private String normalizeSessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank() || sessionId.length() > 64) {
            throw new BizException(ErrorCode.PARAM_INVALID, "sessionId 必填且最长 64 个字符");
        }
        return sessionId;
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            throw new BizException(ErrorCode.PENDING_ACTION_EXPIRED);
        }
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "待确认动作的参数已损坏");
        }
    }
}
