package com.campus.event.module.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 我的票夹查询参数（GET /api/registrations/my，文档 9.4.3）。
 * <p>
 * status / scope 的非法值由 Service 抛 10001（严格解析）；
 * page / size 不做校验，按文档 3.3 归一化（page&lt;1 按 1、size&gt;100 按 100）。
 */
@Data
@Schema(description = "我的票夹查询参数")
public class RegistrationQueryReq {

    @Schema(description = "报名状态，不传返回全部", example = "REGISTERED",
            allowableValues = {"REGISTERED", "CHECKED_IN", "CANCELLED", "REFUNDED"})
    private String status;

    @Schema(description = "范围：upcoming 未开始（默认）/ past 已开场 / all 全部",
            example = "upcoming", defaultValue = "upcoming")
    private String scope = "upcoming";

    @Schema(description = "页码，从 1 开始", example = "1", defaultValue = "1")
    private Integer page = 1;

    @Schema(description = "每页条数，上限 100", example = "10", defaultValue = "10")
    private Integer size = 10;
}
