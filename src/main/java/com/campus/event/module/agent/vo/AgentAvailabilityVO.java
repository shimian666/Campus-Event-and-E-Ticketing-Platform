package com.campus.event.module.agent.vo;

import lombok.Data;

import java.util.List;

/**
 * checkTicketAvailability 的返回体（文档 14.5.3）。
 *
 * <p>两层容量一起给：capacity-booked 是场次名额，availableStock 是票量。
 * 报名时两层同时扣减，任何一层不足都会失败，模型必须两个数都看。
 */
@Data
public class AgentAvailabilityVO {

    private Long sessionId;

    private String sessionStatus;

    private Integer capacity;

    private Integer booked;

    private Integer remaining;

    private List<AgentTicketStockVO> ticketTypes;
}
