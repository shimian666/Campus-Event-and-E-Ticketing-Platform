package com.campus.event.module.agent.tool;

import com.campus.event.module.agent.run.AgentToolRecorder;
import com.campus.event.module.agent.vo.AgentAvailabilityVO;
import com.campus.event.module.agent.vo.AgentTicketStockVO;
import com.campus.event.module.session.service.SessionService;
import com.campus.event.module.session.vo.SessionAvailabilityVO;
import com.campus.event.module.session.vo.TicketStockVO;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工具 3：checkTicketAvailability（文档 14.5.3）。
 *
 * <p>数据源是 M4 的场次余量接口，而不是 M5 的票种余量：模型问的是「这场还有票吗」，
 * 需要场次名额与各票种余量同时给出。可售结论在这里一次算好，不让模型自己判断售卖窗口。
 */
@Component
public class AvailabilityTool {

    private final SessionService sessionService;
    private final AgentToolRecorder recorder;

    public AvailabilityTool(SessionService sessionService, AgentToolRecorder recorder) {
        this.sessionService = sessionService;
        this.recorder = recorder;
    }

    @Tool(description = "实时查询某个场次（或某个票种）当前是否还有票。返回剩余数量与是否可售。"
            + "回答「还有票吗」「能不能报」之前必须先调用本工具，不得凭之前的查询结果推断。")
    public Object checkTicketAvailability(
            @ToolParam(description = "场次 id") Long sessionId,
            @ToolParam(description = "票种 id，可为空；为空则返回该场次全部票种", required = false) Long ticketTypeId) {

        return recorder.call("checkTicketAvailability",
                AgentToolRecorder.args("sessionId", sessionId, "ticketTypeId", ticketTypeId),
                () -> build(sessionService.availability(sessionId), ticketTypeId));
    }

    private AgentAvailabilityVO build(SessionAvailabilityVO availability, Long ticketTypeId) {
        List<AgentTicketStockVO> tickets = availability.getTicketTypes().stream()
                .filter(t -> ticketTypeId == null || ticketTypeId.equals(t.getId()))
                .map(this::toStock)
                .toList();
        if (ticketTypeId != null && tickets.isEmpty()) {
            // 票种不属于这个场次时按「不存在」回答，避免模型把别的场的票推荐出去
            throw new com.campus.event.common.exception.BizException(
                    com.campus.event.common.exception.ErrorCode.TICKET_NOT_FOUND);
        }

        AgentAvailabilityVO vo = new AgentAvailabilityVO();
        vo.setSessionId(availability.getSessionId());
        vo.setSessionStatus(availability.getStatus() == null ? null : availability.getStatus().name());
        vo.setCapacity(availability.getCapacity());
        vo.setBooked(availability.getBooked());
        vo.setRemaining(availability.getRemaining());
        vo.setTicketTypes(tickets);
        return vo;
    }

    private AgentTicketStockVO toStock(TicketStockVO ticket) {
        AgentTicketStockVO vo = new AgentTicketStockVO();
        vo.setTicketTypeId(ticket.getId());
        vo.setName(ticket.getName());
        vo.setType(ticket.getType());
        vo.setPrice(ticket.getPrice());
        vo.setAvailableStock(ticket.getAvailableStock());

        LocalDateTime now = LocalDateTime.now();
        boolean onSaleStatus = "ON_SALE".equals(ticket.getStatus());
        boolean hasStock = ticket.getAvailableStock() != null && ticket.getAvailableStock() > 0;
        boolean beforeStart = ticket.getSaleStart() != null && now.isBefore(ticket.getSaleStart());
        boolean afterEnd = ticket.getSaleEnd() != null && now.isAfter(ticket.getSaleEnd());

        boolean onSale = onSaleStatus && hasStock && !beforeStart && !afterEnd;
        vo.setOnSale(onSale);
        if (!onSale) {
            vo.setReason(!onSaleStatus ? "已下架" : !hasStock ? "已售罄" : beforeStart ? "未开售" : "已停售");
        }
        return vo;
    }
}
