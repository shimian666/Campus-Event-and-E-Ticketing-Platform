package com.campus.event.module.ticket.vo;

import com.campus.event.module.ticket.entity.TicketType;
import com.campus.event.module.ticket.enums.TicketStatus;
import com.campus.event.module.ticket.enums.TicketTypeKind;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 票种出参，列表与详情共用（文档 8.2 的「场次下票种列表」「票种详情」）。
 *
 * <p>status 与 availableStock 同时返回：真正的余量看 availableStock，
 * status 只解释「为什么点不进去」（已下架 / 已售罄）。
 */
@Data
public class TicketTypeVO {

    private Long id;

    private Long eventId;

    private Long sessionId;

    private String name;

    private TicketTypeKind type;

    private BigDecimal price;

    private Integer totalStock;

    private Integer availableStock;

    private LocalDateTime saleStart;

    private LocalDateTime saleEnd;

    /** 1 可退 / 0 不可退，与 M4 的余量投影保持同一口径 */
    private Integer refundable;

    private TicketStatus status;

    public static TicketTypeVO of(TicketType ticket) {
        TicketTypeVO vo = new TicketTypeVO();
        vo.setId(ticket.getId());
        vo.setEventId(ticket.getEventId());
        vo.setSessionId(ticket.getSessionId());
        vo.setName(ticket.getName());
        vo.setType(ticket.getType());
        vo.setPrice(ticket.getPrice());
        vo.setTotalStock(ticket.getTotalStock());
        vo.setAvailableStock(ticket.getAvailableStock());
        vo.setSaleStart(ticket.getSaleStart());
        vo.setSaleEnd(ticket.getSaleEnd());
        vo.setRefundable(ticket.getRefundable());
        vo.setStatus(ticket.getStatus());
        return vo;
    }
}
