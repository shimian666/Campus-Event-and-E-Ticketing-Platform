package com.campus.event.module.agent.tool;

import com.campus.event.module.agent.run.AgentToolRecorder;
import com.campus.event.module.event.dto.AgentEventQuery;
import com.campus.event.module.event.service.EventService;
import com.campus.event.module.event.vo.AgentEventSearchVO;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 工具 1：searchEvents（文档 14.5.1）。
 *
 * <p>参数与描述原样照文档写：模型的工具选择完全依赖这段 description，
 * 改一个字都可能让它漏掉「只有效活动」「日期转换」这些隐含规则。
 */
@Component
public class SearchEventsTool {

    private final EventService eventService;
    private final AgentToolRecorder recorder;

    public SearchEventsTool(EventService eventService, AgentToolRecorder recorder) {
        this.eventService = eventService;
        this.recorder = recorder;
    }

    @Tool(description = "按条件搜索已发布的活动。返回活动 id、标题、分类、时间、场地、最低票价、剩余票数。"
            + "用户提到时间（如本周六、明天晚上）时转换为 dateFrom/dateTo，未提及则留空。")
    public Object searchEvents(
            @ToolParam(description = "关键词，可为空", required = false) String keyword,
            @ToolParam(description = "分类：LECTURE/CONTEST/SHOW/CLUB，可为空", required = false) String category,
            @ToolParam(description = "开始日期 yyyy-MM-dd，可为空", required = false) String dateFrom,
            @ToolParam(description = "结束日期 yyyy-MM-dd，可为空", required = false) String dateTo,
            @ToolParam(description = "是否只返回还有余票的活动", required = false) Boolean onlyAvailable) {

        AgentEventQuery query = new AgentEventQuery();
        query.setKeyword(keyword);
        query.setCategory(category);
        query.setDateFrom(dateFrom);
        query.setDateTo(dateTo);
        query.setOnlyAvailable(onlyAvailable);

        Object result = recorder.call("searchEvents",
                AgentToolRecorder.args("keyword", keyword, "category", category,
                        "dateFrom", dateFrom, "dateTo", dateTo, "onlyAvailable", onlyAvailable),
                () -> eventService.searchForAgent(query));
        if (result instanceof AgentEventSearchVO vo) {
            recorder.attachCount(vo.getTotal());
        }
        return result;
    }
}
