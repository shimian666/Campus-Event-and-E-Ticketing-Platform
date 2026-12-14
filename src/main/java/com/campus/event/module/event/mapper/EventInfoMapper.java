package com.campus.event.module.event.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.module.event.dto.EventQuery;
import com.campus.event.module.event.entity.EventInfo;
import com.campus.event.module.event.enums.EventStatus;
import com.campus.event.module.event.vo.AgentEventSessionVO;
import com.campus.event.module.event.vo.EventListItemVO;
import com.campus.event.module.event.vo.EventSessionVO;
import com.campus.event.module.event.vo.EventSuggestVO;
import com.campus.event.module.event.vo.EventTicketTypeVO;
import com.campus.event.module.event.vo.MyRegistrationVO;
import com.campus.event.module.event.vo.OrganizerBriefVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * event_info 的读写入口，外加三类只读投影与取消级联的批量语句。
 *
 * <p>为什么取消级联写在本模块的 XML 里：文档 6.4.6 把它定成「一个事务内完成」的跨表操作，
 * 依赖方向又不允许 M3 反向依赖 M6/M7/M9，因此这里直接写 registration / ticket_order /
 * payment_record / notice 的 UPDATE 与 INSERT ... SELECT，逻辑全部由 SQL 原子完成。
 * M6/M7/M9 落地后若把这些口径收进各自 Service，本文件的语句要同步改写，不能两边各说一套。
 */
@Mapper
public interface EventInfoMapper extends BaseMapper<EventInfo> {

    /**
     * 活动分页查询，含场次数、最低票价、剩余总量三个聚合列。
     * orderBy 只接受 EventSortField 里的列名，已由白名单校验。
     */
    IPage<EventListItemVO> selectEventPage(IPage<EventListItemVO> page,
                                           @Param("q") EventQuery query,
                                           @Param("status") EventStatus status,
                                           @Param("organizerId") Long organizerId,
                                           @Param("orderBy") String orderBy);

    OrganizerBriefVO selectOrganizer(@Param("userId") Long userId);

    List<EventSessionVO> selectSessions(@Param("eventId") Long eventId, @Param("onlyOpen") boolean onlyOpen);

    List<EventTicketTypeVO> selectTicketTypes(@Param("eventId") Long eventId, @Param("onlyOpen") boolean onlyOpen);

    /** 智能体检索用：一次取回多个活动的开放场次，按开始时间升序（文档 14.5.1） */
    List<AgentEventSessionVO> selectAgentSessions(@Param("eventIds") List<Long> eventIds);

    MyRegistrationVO selectMyRegistration(@Param("userId") Long userId, @Param("eventId") Long eventId);

    List<EventSuggestVO> selectSuggest(@Param("keyword") String keyword, @Param("limit") int limit);

    long countSessions(@Param("eventId") Long eventId);

    /** 第一个「一个票种都没配」的场次标题，全部配齐时返回 null（文档 6.4.5 第 4 项） */
    String selectSessionWithoutTickets(@Param("eventId") Long eventId);

    /** 场次时间落在活动时间之外、或自身 end <= start 的场次数（文档 6.4.5 第 5 项） */
    int countSessionsOutOfRange(@Param("eventId") Long eventId,
                                @Param("startTime") LocalDateTime startTime,
                                @Param("endTime") LocalDateTime endTime);

    int updatePublish(@Param("eventId") Long eventId, @Param("organizerId") Long organizerId);

    int updateCancel(@Param("eventId") Long eventId);

    int updateFinish(@Param("eventId") Long eventId);

    int closeSessions(@Param("eventId") Long eventId);

    int finishSessions(@Param("eventId") Long eventId);

    int deleteDraft(@Param("eventId") Long eventId);

    long countRegistrations(@Param("eventId") Long eventId);

    // ---------- 取消活动的级联（文档 6.4.6） ----------

    int insertCancelNotices(@Param("eventId") Long eventId, @Param("title") String title);

    /** 未签到报名的库存回滚，按报名数逐张加回 available_stock */
    int restoreTicketStock(@Param("eventId") Long eventId);

    /** 未签到报名的名额回滚，booked 不允许被减成负数 */
    int restoreSessionBooked(@Param("eventId") Long eventId);

    int cancelRegistrations(@Param("eventId") Long eventId);

    int refundPaidOrders(@Param("eventId") Long eventId);

    int refundPaymentRecords(@Param("eventId") Long eventId);

    int cancelPendingOrders(@Param("eventId") Long eventId);
}
