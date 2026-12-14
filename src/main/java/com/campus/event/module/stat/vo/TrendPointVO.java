package com.campus.event.module.stat.vo;

import lombok.Data;

import java.time.LocalDate;

/**
 * 近 7 天报名趋势的一个点。
 *
 * <p>只返回有报名的日期：没有报名的日子不出现在数组里，前端补零，
 * 避免 SQL 造日期序列（MySQL 8 要递归 CTE，不如前端补零直接）。
 */
@Data
public class TrendPointVO {

    private LocalDate date;

    private long count;
}
