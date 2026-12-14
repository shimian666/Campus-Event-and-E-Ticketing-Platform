package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 单张票的核验记录（GET /api/registrations/{id}/checkin-record）。
 * <p>
 * 不套分页：一张票的记录天然是「1 条成功 + 若干条失败」，量级是个位数，
 * 分页只会让前端多写一层。文档 9.3 第 8 号接口也只要求「该票的核验记录」。
 */
@Data
@Schema(description = "单票核验记录")
public class TicketCheckinRecordVO {

    @Schema(description = "核验记录 id", example = "901")
    private Long id;

    @Schema(description = "核验结果", example = "SUCCESS",
            allowableValues = {"SUCCESS", "DUPLICATE", "INVALID", "EXPIRED", "WRONG_SESSION"})
    private String result;

    @Schema(description = "核验说明（现场给核验员看的文案）", example = "核验成功，请入场")
    private String message;

    @Schema(description = "被扫描的票码", example = "EVT7K3M9Q2XB5N8")
    private String ticketCode;

    @Schema(description = "核验时间", example = "2026-12-20 18:52:10")
    private String createdAt;

    @Schema(description = "核验员（脱敏为「姓*」）", example = "张*")
    private String checkerName;
}
