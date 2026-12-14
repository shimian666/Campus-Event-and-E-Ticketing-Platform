package com.campus.event.module.agent.tool;

import com.campus.event.config.AgentProperties;
import com.campus.event.module.agent.run.AgentToolRecorder;
import com.campus.event.module.agent.service.PendingAction;
import com.campus.event.module.agent.service.PendingActionStore;
import com.campus.event.module.agent.vo.PendingActionResultVO;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.security.CurrentUser;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 工具 6：cancelRegistration（需确认，文档 14.5.6）。
 *
 * <p>摘要里必须带报名单号与场次：用户要确认的是「取消哪一张票」，
 * 只说活动名在一个人报了多场时是有歧义的。
 */
@Component
public class CancelRegistrationTool {

    private static final String TYPE = "CANCEL_REGISTRATION";

    private final RegistrationService registrationService;
    private final PendingActionStore pendingActionStore;
    private final AgentProperties properties;
    private final AgentToolRecorder recorder;

    public CancelRegistrationTool(RegistrationService registrationService,
                                  PendingActionStore pendingActionStore,
                                  AgentProperties properties,
                                  AgentToolRecorder recorder) {
        this.registrationService = registrationService;
        this.pendingActionStore = pendingActionStore;
        this.properties = properties;
        this.recorder = recorder;
    }

    @Tool(description = "取消当前用户的某条报名。同样返回待确认摘要，用户确认后才执行。"
            + "调用前先用 getMyRegistrations 找到对应 registrationId，并说明将取消哪一场。")
    public Object cancelRegistration(@ToolParam(description = "报名 id") Long registrationId) {
        return recorder.call("cancelRegistration",
                AgentToolRecorder.args("registrationId", registrationId),
                () -> {
                    // detail 会做归属校验：不是本人的报名在这里就 20003，不会生成待确认动作
                    RegistrationDetailVO detail = registrationService.detail(registrationId);

                    String summary = "取消「" + detail.getEventTitle() + "」" + detail.getSessionTitle()
                            + " 的报名（报名单号 " + detail.getRegistrationNo() + "）";

                    Map<String, Object> params = Map.of("registrationId", registrationId);
                    Map<String, Object> cardDetail = AgentToolRecorder.args(
                            "registrationId", registrationId,
                            "registrationNo", detail.getRegistrationNo(),
                            "eventTitle", detail.getEventTitle(),
                            "sessionTitle", detail.getSessionTitle(),
                            "startTime", detail.getStartTime(),
                            "status", detail.getStatus());

                    PendingAction action = pendingActionStore.create(
                            CurrentUser.id(), TYPE, params, summary, cardDetail);
                    return PendingActionResultVO.of(action, properties.getPendingTtlSeconds());
                });
    }
}
