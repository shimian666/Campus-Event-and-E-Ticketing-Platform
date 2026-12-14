package com.campus.event.module.stat.service.impl;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.stat.mapper.StatMapper;
import com.campus.event.module.stat.service.StatService;
import com.campus.event.module.stat.vo.AdminOverviewVO;
import com.campus.event.module.stat.vo.EventBriefVO;
import com.campus.event.module.stat.vo.EventCountVO;
import com.campus.event.module.stat.vo.EventStatisticsVO;
import com.campus.event.module.stat.vo.ExportRowVO;
import com.campus.event.module.stat.vo.OrganizerOverviewVO;
import com.campus.event.module.stat.vo.RegistrationStatVO;
import com.campus.event.module.stat.vo.SessionStatVO;
import com.campus.event.module.stat.vo.StockSummaryVO;
import com.campus.event.module.stat.vo.StockVO;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * M10 统计实现：只读，不开事务（没有写操作，也不需要一致性快照之外的东西）。
 *
 * <p>所有数字来自聚合 SQL；这里只做三件 SQL 不适合做的事：
 * 百分比格式化、派生的 soldCount、以及活动归属校验。
 */
@Service
public class StatServiceImpl implements StatService {

    /** 文档 13.6：待开始场次按开始时间升序取前 5 */
    private static final int UPCOMING_LIMIT = 5;

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final String ZERO_RATE = "0.00";

    private final StatMapper statMapper;

    public StatServiceImpl(StatMapper statMapper) {
        this.statMapper = statMapper;
    }

    @Override
    public OrganizerOverviewVO organizerOverview() {
        Long organizerId = CurrentUser.id();

        EventCountVO eventCount = statMapper.countEventsByOrganizer(organizerId);
        RegistrationStatVO registration = statMapper.countRegistrationsByOrganizer(organizerId);

        OrganizerOverviewVO vo = new OrganizerOverviewVO();
        vo.setEventCount(eventCount);
        vo.setRegistrationCount(registration.getRegistrationCount());
        vo.setCheckInCount(registration.getCheckInCount());
        vo.setAttendRate(rate(registration.getCheckInCount(), registration.getRegistrationCount()));
        vo.setUpcomingSessions(statMapper.selectUpcomingSessions(organizerId, UPCOMING_LIMIT));
        vo.setTrend7d(statMapper.selectTrend7d(organizerId));
        return vo;
    }

    @Override
    public EventStatisticsVO eventStatistics(Long eventId) {
        EventBriefVO event = requireEventAccess(eventId);

        RegistrationStatVO registration = statMapper.countRegistrationsByEvent(eventId);
        List<SessionStatVO> bySession = statMapper.selectSessionStats(eventId);
        bySession.forEach(s -> s.setAttendRate(rate(s.getCheckInCount(), s.getRegistrationCount())));

        EventStatisticsVO vo = new EventStatisticsVO();
        vo.setEventId(event.getId());
        vo.setEventTitle(event.getTitle());
        vo.setRegistrationCount(registration.getRegistrationCount());
        vo.setCheckInCount(registration.getCheckInCount());
        vo.setAttendRate(rate(registration.getCheckInCount(), registration.getRegistrationCount()));
        vo.setCancelledCount(registration.getCancelledCount());
        vo.setRefundedCount(registration.getRefundedCount());
        vo.setBySession(bySession);
        vo.setByTicketType(statMapper.selectTicketTypeStats(eventId));
        return vo;
    }

    @Override
    public StockSummaryVO eventStock(Long eventId) {
        EventBriefVO event = requireEventAccess(eventId);

        List<StockVO> ticketTypes = statMapper.selectStock(eventId);
        for (StockVO stock : ticketTypes) {
            // 已售 = 总库存 - 余量。口径见文档 13.6；不用报名表反推，报名取消后余量会回补
            int sold = stock.getTotalStock() - stock.getAvailableStock();
            stock.setSoldCount(sold);
            stock.setSoldOutRate(rate(sold, stock.getTotalStock()));
        }

        StockSummaryVO vo = new StockSummaryVO();
        vo.setEventId(event.getId());
        vo.setEventTitle(event.getTitle());
        vo.setTicketTypes(ticketTypes);
        return vo;
    }

    @Override
    public List<ExportRowVO> exportRows(Long eventId) {
        requireEventAccess(eventId);
        return statMapper.selectExportRows(eventId);
    }

    @Override
    public AdminOverviewVO adminOverview() {
        RegistrationStatVO registration = statMapper.countRegistrations();

        AdminOverviewVO vo = new AdminOverviewVO();
        vo.setUserCount(statMapper.countUsers());
        vo.setEventCount(statMapper.countEvents());
        vo.setRegistrationCount(registration.getRegistrationCount());
        vo.setCheckInCount(registration.getCheckInCount());
        vo.setPaidAmount(statMapper.sumPaidAmount());
        return vo;
    }

    /**
     * 「ORGANIZER 本人 / ADMIN」的统一判定：管理员直接放行，组织者只能看自己发布的活动。
     * 活动不存在与不属于本人分开返回 30001 / 20003，前端能区分「id 错了」和「点错入口」。
     */
    private EventBriefVO requireEventAccess(Long eventId) {
        EventBriefVO event = statMapper.selectEventBrief(eventId);
        if (event == null) {
            throw new BizException(ErrorCode.EVENT_NOT_FOUND);
        }
        LoginUser user = CurrentUser.require();
        if (!user.isAdmin() && !event.getOrganizerId().equals(user.id())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        return event;
    }

    /**
     * 百分比统一两位小数字符串；分母为 0 返回 "0.00" 而不是 null 或 NaN（文档 11.4.3、13.6）。
     */
    private static String rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return ZERO_RATE;
        }
        return BigDecimal.valueOf(numerator)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP)
                .toPlainString();
    }
}
