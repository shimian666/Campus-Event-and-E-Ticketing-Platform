package com.campus.event.module.checkin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 到场统计的票种分布（文档 11.4.3 的 byTicketType）。
 */
@Data
@Schema(description = "到场统计的票种分布")
public class CheckinTicketTypeStatVO {

    @Schema(description = "票种 ID", example = "1")
    private Long ticketTypeId;

    @Schema(description = "票种名称", example = "普通票")
    private String name;

    @Schema(description = "该票种的有效报名数", example = "120")
    private long registrationCount;

    @Schema(description = "该票种的已签到人数", example = "85")
    private long checkInCount;
}
