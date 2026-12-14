package com.campus.event.module.agent.tool;

import com.campus.event.config.AgentProperties;
import com.campus.event.module.agent.run.AgentToolRecorder;
import com.campus.event.module.agent.service.PendingAction;
import com.campus.event.module.agent.service.PendingActionStore;
import com.campus.event.module.agent.vo.PendingActionResultVO;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.AgentRegistrationPreviewVO;
import com.campus.event.security.CurrentUser;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 工具 5：createRegistration（需确认，文档 14.5.5）。
 *
 * <p>工具内部只做两件事：调 {@code previewRegister} 做完整校验，把参数写进待确认存储。
 * 真正的写库发生在确认接口里，并且会重新走一遍校验——用户点确认与点按钮之间
 * 名额可能已经没了，这正是文档要求「确认后再次校验名额」的落点。
 */
@Component
public class CreateRegistrationTool {

    private static final String TYPE = "CREATE_REGISTRATION";

    private final RegistrationService registrationService;
    private final PendingActionStore pendingActionStore;
    private final AgentProperties properties;
    private final AgentToolRecorder recorder;

    public CreateRegistrationTool(RegistrationService registrationService,
                                  PendingActionStore pendingActionStore,
                                  AgentProperties properties,
                                  AgentToolRecorder recorder) {
        this.registrationService = registrationService;
        this.pendingActionStore = pendingActionStore;
        this.properties = properties;
        this.recorder = recorder;
    }

    @Tool(description = "为当前用户创建活动报名。此工具不会立即写库：它会返回一份待确认摘要，"
            + "由用户在界面上点击确认后才真正执行。调用前必须先调用 checkTicketAvailability 确认有余票，"
            + "并向用户说明活动名称、场次时间、票种与价格。付费票与实名票不能通过本工具报名。")
    public Object createRegistration(
            @ToolParam(description = "场次 id") Long sessionId,
            @ToolParam(description = "票种 id") Long ticketTypeId) {

        return recorder.call("createRegistration",
                AgentToolRecorder.args("sessionId", sessionId, "ticketTypeId", ticketTypeId),
                () -> {
                    AgentRegistrationPreviewVO preview =
                            registrationService.previewRegister(sessionId, ticketTypeId);

                    String summary = "报名「" + preview.getEventTitle() + "」" + preview.getSessionTitle()
                            + " · " + preview.getTicketTypeName() + " · " + priceText(preview.getAmount());

                    Map<String, Object> params = Map.of(
                            "sessionId", sessionId,
                            "ticketTypeId", ticketTypeId);
                    PendingAction action = pendingActionStore.create(
                            CurrentUser.id(), TYPE, params, summary, preview);
                    return PendingActionResultVO.of(action, properties.getPendingTtlSeconds());
                });
    }

    private String priceText(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) == 0) {
            return "免费";
        }
        return amount.stripTrailingZeros().toPlainString() + " 元，需在详情页支付";
    }
}
