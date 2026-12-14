package com.campus.event.module.checkin.vo;

import lombok.Data;

/**
 * 到场统计的票种分布（文档 11.4.3 的 byTicketType）。
 */
@Data
public class CheckinTicketTypeStatVO {

    private Long ticketTypeId;

    private String name;

    private long registrationCount;

    private long checkInCount;
}
