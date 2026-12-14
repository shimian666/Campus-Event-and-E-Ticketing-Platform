package com.campus.event.module.agent.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * checkTicketAvailability 的返回体（文档 14.5.3）。
 *
 * <p>两层容量一起给：capacity-booked 是场次名额，availableStock 是票量。
 * 报名时两层同时扣减，任何一层不足都会失败，模型必须两个数都看。
 */
@Data
@Schema(description = "票量查询返回体，同时给出场次名额与票量两层容量")
public class AgentAvailabilityVO {

    @Schema(description = "场次 ID", example = "1")
    private Long sessionId;

    @Schema(description = "场次状态，如 OPEN / CLOSED", example = "OPEN")
    private String sessionStatus;

    @Schema(description = "场次容量（名额上限）", example = "120")
    private Integer capacity;

    @Schema(description = "已占位名额数", example = "120")
    private Integer booked;

    @Schema(description = "剩余名额，即容量减已占位", example = "120")
    private Integer remaining;

    @Schema(description = "该场次下各票种的余量")
    private List<AgentTicketStockVO> ticketTypes;
}
