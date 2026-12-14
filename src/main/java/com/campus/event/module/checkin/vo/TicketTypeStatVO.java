package com.campus.event.module.checkin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 票种维度的到场统计项（不算到场率，理由见 TicketTypeStatRow）。
 */
@Data
@Schema(description = "票种维度到场统计")
public class TicketTypeStatVO {

    @Schema(description = "票种 id", example = "51")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String name;

    @Schema(description = "有效报名数", example = "98")
    private Long registrationCount;

    @Schema(description = "已签到数", example = "84")
    private Long checkInCount;
}
