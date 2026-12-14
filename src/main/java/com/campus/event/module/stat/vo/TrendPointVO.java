package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

/**
 * 近 7 天报名趋势的一个点。
 *
 * <p>只返回有报名的日期：没有报名的日子不出现在数组里，前端补零，
 * 避免 SQL 造日期序列（MySQL 8 要递归 CTE，不如前端补零直接）。
 */
@Data
@Schema(description = "近 7 天报名趋势的一个点，只含有报名的日期")
public class TrendPointVO {

    @Schema(description = "日期", example = "2026-12-20")
    private LocalDate date;

    @Schema(description = "当日报名数", example = "120")
    private long count;
}
