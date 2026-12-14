package com.campus.event.module.event.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 活动详情里的「我的报名」摘要，让前端把「立即报名」换成「查看我的票」。
 *
 * <p>只取最近一条有效报名（REGISTERED / CHECKED_IN）；已取消与已退票不算。
 */
@Data
@Schema(description = "活动详情中的我的报名摘要")
public class MyRegistrationVO {

    @Schema(description = "报名 ID", example = "1")
    private Long id;

    @Schema(description = "场次 ID", example = "1")
    private Long sessionId;

    /** REGISTERED / CHECKED_IN 原样透出 */
    @Schema(description = "报名状态，取值 REGISTERED / CHECKED_IN", example = "REGISTERED")
    private String status;
}
