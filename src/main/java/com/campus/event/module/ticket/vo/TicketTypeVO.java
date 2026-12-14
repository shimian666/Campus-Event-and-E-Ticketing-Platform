package com.campus.event.module.ticket.vo;

import com.campus.event.module.ticket.entity.TicketType;
import com.campus.event.module.ticket.enums.TicketStatus;
import com.campus.event.module.ticket.enums.TicketTypeKind;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "票种出参，列表与详情共用")
public class TicketTypeVO {

    @Schema(description = "票种 ID", example = "1")
    private Long id;

    @Schema(description = "所属活动 ID", example = "1")
    private Long eventId;

    @Schema(description = "所属场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "票种名称", example = "学生票")
    private String name;

    @Schema(description = "票种类型，取值 FREE / PAID / REALNAME", example = "PAID")
    private TicketTypeKind type;

    @Schema(description = "票价", example = "120.00")
    private BigDecimal price;

    @Schema(description = "库存总量", example = "100")
    private Integer totalStock;

    @Schema(description = "当前可售余量，判断是否有票以此为准", example = "100")
    private Integer availableStock;

    @Schema(description = "开售时间，为空表示不限", example = "2026-12-01 00:00:00")
    private LocalDateTime saleStart;

    @Schema(description = "停售时间，为空表示不限", example = "2026-12-20 18:00:00")
    private LocalDateTime saleEnd;

    /** 1 可退 / 0 不可退，与 M4 的余量投影保持同一口径 */
    @Schema(description = "是否可退，1 表示可退、0 表示不可退", example = "1")
    private Integer refundable;

    @Schema(description = "票种状态，取值 ON_SALE / SOLD_OUT / OFFLINE", example = "ON_SALE")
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
