package com.campus.event.module.stat.service;

import com.campus.event.module.stat.vo.AdminOverviewVO;
import com.campus.event.module.stat.vo.EventStatisticsVO;
import com.campus.event.module.stat.vo.ExportRowVO;
import com.campus.event.module.stat.vo.OrganizerOverviewVO;
import com.campus.event.module.stat.vo.StockSummaryVO;

import java.util.List;

/**
 * M10 只读统计服务。
 *
 * <p>「ORGANIZER 本人 / ADMIN」这一档权限在这里落地：Controller 只挡角色，
 * 数据归属由 {@code requireEventAccess} 判定，越权返回 20003、活动不存在返回 30001。
 */
public interface StatService {

    OrganizerOverviewVO organizerOverview();

    EventStatisticsVO eventStatistics(Long eventId);

    StockSummaryVO eventStock(Long eventId);

    /** 导出用明细，权限校验与 statistics 一致 */
    List<ExportRowVO> exportRows(Long eventId);

    AdminOverviewVO adminOverview();
}
