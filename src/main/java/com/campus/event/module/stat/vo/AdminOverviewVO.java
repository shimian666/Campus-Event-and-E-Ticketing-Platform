package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * GET /api/admin/overview 的响应体（文档 13.2：用户数、活动数、报名数、支付总额）。
 *
 * <p>eventCount 与组织者概览同型，前端可以复用同一个图表组件。
 */
@Data
@Schema(description = "平台概览响应体，含用户数、活动数、报名数与支付总额")
public class AdminOverviewVO {

    @Schema(description = "平台用户数，按角色拆分")
    private UserCountVO userCount;

    @Schema(description = "活动数，按状态拆分")
    private EventCountVO eventCount;

    @Schema(description = "全平台有效报名数", example = "120")
    private long registrationCount;

    @Schema(description = "全平台已签到人数", example = "85")
    private long checkInCount;

    /** 支付总额，BigDecimal 由 JacksonConfig 统一序列化成两位小数字符串 */
    @Schema(description = "支付总额，序列化为两位小数字符串", example = "120.00")
    private BigDecimal paidAmount;
}
