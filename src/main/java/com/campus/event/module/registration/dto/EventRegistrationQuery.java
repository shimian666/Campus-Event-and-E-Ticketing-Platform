package com.campus.event.module.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 活动报名名单查询条件（文档 9.4.7 的 GET /api/events/{eventId}/registrations）。
 *
 * <p>keyword 同时匹配报名单号、票码与姓名；姓名匹配要用到 sys_user 的 JOIN，
 * 因此拼在一条 SQL 里，而不是先查 id 列表再二次查询。
 */
@Data
@Schema(description = "活动报名名单查询条件")
public class EventRegistrationQuery {

    /** 按场次筛选，可空表示整个活动 */
    @Schema(description = "按场次筛选，为空表示查询整个活动", example = "1")
    private Long sessionId;

    /** REGISTERED / CHECKED_IN / CANCELLED / REFUNDED，可空表示全部 */
    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED，为空表示全部", example = "REGISTERED")
    private String status;

    /** 报名单号 / 票码 / 姓名 模糊匹配，可空 */
    @Schema(description = "报名单号、票码或姓名的模糊匹配关键字", example = "TC20261220000001")
    private String keyword;

    @Schema(description = "页码，从 1 开始", example = "1")
    private int page = 1;

    @Schema(description = "每页条数", example = "10")
    private int size = 10;
}
