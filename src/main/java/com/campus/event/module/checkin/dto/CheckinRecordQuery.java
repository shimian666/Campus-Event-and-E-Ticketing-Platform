package com.campus.event.module.checkin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 核验记录查询条件（文档 11.3 第 2 条）。
 *
 * <p>三个过滤条件都可空：核验员按现场需要看某一场的全部扫码，
 * 组织者按活动看，管理员看全平台。
 */
@Data
@Schema(description = "核验记录查询条件，三个过滤条件均可空")
public class CheckinRecordQuery {

    /** 按活动筛选，可空 */
    @Schema(description = "按活动筛选的活动 ID，可空", example = "1")
    private Long eventId;

    /** 按场次筛选，可空 */
    @Schema(description = "按场次筛选的场次 ID，可空", example = "1")
    private Long sessionId;

    /** SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION，可空表示全部 */
    @Schema(description = "按核验结果筛选，空表示全部", example = "SUCCESS")
    private String result;

    @Schema(description = "页码，从 1 开始", example = "1")
    private int page = 1;

    @Schema(description = "每页条数", example = "10")
    private int size = 10;
}
