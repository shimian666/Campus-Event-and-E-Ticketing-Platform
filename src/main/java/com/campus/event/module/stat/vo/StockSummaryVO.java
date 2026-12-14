package com.campus.event.module.stat.vo;

import lombok.Data;

import java.util.List;

/**
 * GET /api/organizer/events/{id}/stock 的响应体：一次返回该活动全部票种的余量与售罄率。
 */
@Data
public class StockSummaryVO {

    private Long eventId;

    private String eventTitle;

    private List<StockVO> ticketTypes;
}
