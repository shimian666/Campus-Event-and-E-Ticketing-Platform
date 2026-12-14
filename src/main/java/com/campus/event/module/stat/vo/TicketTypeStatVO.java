package com.campus.event.module.stat.vo;

import lombok.Data;

/**
 * 单活动按票种的分布。
 */
@Data
public class TicketTypeStatVO {

    private Long ticketTypeId;

    private String name;

    private long registrationCount;

    private long checkInCount;
}
