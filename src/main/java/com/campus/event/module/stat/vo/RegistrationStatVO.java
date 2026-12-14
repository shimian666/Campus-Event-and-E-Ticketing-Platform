package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 报名口径统计（文档 13.6）：
 * 报名数只算 REGISTERED + CHECKED_IN，不含取消与退票；签到数以报名状态为准。
 */
@Data
@Schema(description = "报名口径统计，报名数只算已报名与已签到")
public class RegistrationStatVO {

    @Schema(description = "有效报名数，即 REGISTERED + CHECKED_IN", example = "120")
    private long registrationCount;

    @Schema(description = "已签到人数", example = "85")
    private long checkInCount;

    @Schema(description = "已取消报名数", example = "5")
    private long cancelledCount;

    @Schema(description = "已退票报名数", example = "3")
    private long refundedCount;
}
