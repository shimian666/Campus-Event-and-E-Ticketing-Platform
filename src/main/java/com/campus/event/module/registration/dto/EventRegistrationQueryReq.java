package com.campus.event.module.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 活动报名名单查询参数（GET /api/events/{eventId}/registrations，文档 9.4.7）。
 * <p>
 * keyword 的匹配面固定为「报名单号 / 票码 / 姓名」三项：现场点名时工作人员手上只有
 * 这三样东西之一。不匹配学号——学号在名单里是脱敏的，用它搜等于让前端拿脱敏串去撞真值。
 */
@Data
@Schema(description = "活动报名名单查询参数")
public class EventRegistrationQueryReq {

    @Schema(description = "按场次筛选，不传则整个活动", example = "31")
    private Long sessionId;

    @Schema(description = "按状态筛选", example = "REGISTERED",
            allowableValues = {"REGISTERED", "CHECKED_IN", "CANCELLED", "REFUNDED"})
    private String status;

    @Size(max = 64, message = "关键词过长")
    @Schema(description = "报名单号 / 票码 / 姓名模糊匹配", example = "熊")
    private String keyword;

    @Schema(description = "页码，从 1 开始", example = "1", defaultValue = "1")
    private Integer page = 1;

    @Schema(description = "每页条数，上限 100", example = "10", defaultValue = "10")
    private Integer size = 10;
}
