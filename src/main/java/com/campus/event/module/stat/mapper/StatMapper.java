package com.campus.event.module.stat.mapper;

import com.campus.event.module.stat.vo.EventBriefVO;
import com.campus.event.module.stat.vo.EventCountVO;
import com.campus.event.module.stat.vo.ExportRowVO;
import com.campus.event.module.stat.vo.RegistrationStatVO;
import com.campus.event.module.stat.vo.SessionStatVO;
import com.campus.event.module.stat.vo.StockVO;
import com.campus.event.module.stat.vo.TicketTypeStatVO;
import com.campus.event.module.stat.vo.TrendPointVO;
import com.campus.event.module.stat.vo.UpcomingSessionVO;
import com.campus.event.module.stat.vo.UserCountVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

/**
 * M10 的只读 Mapper。
 *
 * <p>三条硬约束（文档 13.1）：
 * <ul>
 *   <li>全部用 SQL 聚合，禁止查出明细在 Java 里循环计数；</li>
 *   <li>不引用任何模块的 Entity，返回值都是本模块的只读 VO，跨模块只认表名与列名；</li>
 *   <li>只发 SELECT，不提供任何写方法。</li>
 * </ul>
 */
@Mapper
public interface StatMapper {

    // ---------- 组织者概览 ----------

    EventCountVO countEventsByOrganizer(@Param("organizerId") Long organizerId);

    RegistrationStatVO countRegistrationsByOrganizer(@Param("organizerId") Long organizerId);

    List<TrendPointVO> selectTrend7d(@Param("organizerId") Long organizerId);

    List<UpcomingSessionVO> selectUpcomingSessions(@Param("organizerId") Long organizerId,
                                                   @Param("limit") int limit);

    // ---------- 单活动 ----------

    /** 归属校验与标题来源，查不到返回 null */
    EventBriefVO selectEventBrief(@Param("eventId") Long eventId);

    RegistrationStatVO countRegistrationsByEvent(@Param("eventId") Long eventId);

    List<SessionStatVO> selectSessionStats(@Param("eventId") Long eventId);

    List<TicketTypeStatVO> selectTicketTypeStats(@Param("eventId") Long eventId);

    List<StockVO> selectStock(@Param("eventId") Long eventId);

    List<ExportRowVO> selectExportRows(@Param("eventId") Long eventId);

    // ---------- 平台概览 ----------

    UserCountVO countUsers();

    EventCountVO countEvents();

    RegistrationStatVO countRegistrations();

    BigDecimal sumPaidAmount();
}
