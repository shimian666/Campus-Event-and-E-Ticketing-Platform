package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 单活动按票种的分布。
 */
@Data
@Schema(description = "单活动按票种的分布")
public class TicketTypeStatVO {

    @Schema(description = "票种 ID", example = "1")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String name;

    @Schema(description = "该票种的有效报名数", example = "120")
    private long registrationCount;

    @Schema(description = "该票种的已签到人数", example = "85")
    private long checkInCount;
}
