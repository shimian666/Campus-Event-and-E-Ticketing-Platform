package com.campus.event.module.checkin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 核验记录查询条件（GET /api/checkin/records，文档 11.3 第 2 号）。
 * <p>
 * eventId 与 sessionId 都可以为空（核验员看自己全部扫码记录）；
 * ORGANIZER 的可见范围由 Service 强制收窄到自己组织的活动，**不信任前端传的过滤条件**。
 */
@Data
@Schema(description = "核验记录查询条件")
public class CheckinRecordQueryReq {

    @Schema(description = "活动 id", example = "21")
    private Long eventId;

    @Schema(description = "场次 id", example = "31")
    private Long sessionId;

    @Schema(description = "结果过滤", example = "SUCCESS",
            allowableValues = {"SUCCESS", "DUPLICATE", "INVALID", "EXPIRED", "WRONG_SESSION"})
    private String result;

    @Schema(description = "页码，从 1 开始", example = "1")
    private Integer page;

    @Schema(description = "每页条数，超过 100 按 100 处理", example = "20")
    private Integer size;
}
