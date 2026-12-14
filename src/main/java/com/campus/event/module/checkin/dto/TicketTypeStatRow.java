package com.campus.event.module.checkin.dto;

import lombok.Data;

/**
 * 票种维度到场统计（byTicketType 一项）。
 * <p>
 * 只给报名数与签到数，不算到场率：单个票种可能只有十几张，两位小数的百分比没有决策价值，
 * 反而容易在答辩时被追问「分母到底是谁」。
 */
@Data
public class TicketTypeStatRow {

    private Long ticketTypeId;
    private String name;
    private Long registrationCount;
    private Long checkInCount;
}
