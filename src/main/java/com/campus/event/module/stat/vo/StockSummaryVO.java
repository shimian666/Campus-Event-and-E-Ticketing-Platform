package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * GET /api/organizer/events/{id}/stock 的响应体：一次返回该活动全部票种的余量与售罄率。
 */
@Data
@Schema(description = "活动库存汇总响应体，含全部票种的余量与售罄率")
public class StockSummaryVO {

    @Schema(description = "活动 ID", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "2026 校园歌手大赛")
    private String eventTitle;

    @Schema(description = "该活动下各票种的库存列表")
    private List<StockVO> ticketTypes;
}
