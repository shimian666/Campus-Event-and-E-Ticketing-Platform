package com.campus.event.module.agent.tool;

import com.campus.event.module.agent.run.AgentToolRecorder;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.AgentMyRegistrationVO;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 工具 4：getMyRegistrations（文档 14.5.4）。
 * 时间冲突的结论由服务端算好，模型只负责转述，不在工具里做区间比较。
 */
@Component
public class MyRegistrationsTool {

    private final RegistrationService registrationService;
    private final AgentToolRecorder recorder;

    public MyRegistrationsTool(RegistrationService registrationService, AgentToolRecorder recorder) {
        this.registrationService = registrationService;
        this.recorder = recorder;
    }

    @Tool(description = "查询当前登录用户已报名的活动及场次时间，用于判断时间冲突。userId 由系统注入，不得传参。")
    public Object getMyRegistrations(
            @ToolParam(description = "开始日期 yyyy-MM-dd，可为空", required = false) String dateFrom,
            @ToolParam(description = "结束日期 yyyy-MM-dd，可为空", required = false) String dateTo) {

        Object result = recorder.call("getMyRegistrations",
                AgentToolRecorder.args("dateFrom", dateFrom, "dateTo", dateTo),
                () -> registrationService.listMine(dateFrom, dateTo));
        if (result instanceof AgentMyRegistrationVO vo) {
            recorder.attachCount(vo.getCount());
        }
        return result;
    }
}
