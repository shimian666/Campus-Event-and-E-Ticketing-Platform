package com.campus.event.module.session.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.session.entity.EventSession;
import com.campus.event.module.session.enums.SessionStatus;
import com.campus.event.module.session.vo.TicketStockVO;
import com.campus.event.module.venue.vo.VenueConflictVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * event_session 的读写入口。
 *
 * <p>常规读取（列表、详情）走 BaseMapper 的 selectById / selectList，逻辑删除由全局配置附加 deleted = 0；
 * 下面这些方法都是「必须原子完成、不能用先查后改」的语句：
 * <ul>
 *   <li>冲突检测：半开区间重叠判定，命中 idx_session_venue_time（文档 7.4.2）；</li>
 *   <li>修改场次：booked 同时作为 WHERE 条件，与并发报名互斥（文档 7.4.3）；</li>
 *   <li>删除场次：booked = 0 才允许逻辑删除；</li>
 *   <li>票种库存合计：容量下限校验用，M5 落地后改由门票种 Service 提供。</li>
 * </ul>
 *
 * <p>venue_name 的回填写在 event_info 上：M4 依赖 M3（单向），由本模块写活动的冗余主场地字段，
 * 方向正确；反过来 M3 不能调用本模块。
 */
@Mapper
public interface SessionMapper extends BaseMapper<EventSession> {

    /**
     * 指定场地与时间段内重叠的未结束场次（文档 7.4.2）。
     * excludeSessionId 用于修改场次时排除自己。
     */
    List<VenueConflictVO> selectConflicts(@Param("venueId") Long venueId,
                                          @Param("startTime") LocalDateTime startTime,
                                          @Param("endTime") LocalDateTime endTime,
                                          @Param("excludeSessionId") Long excludeSessionId);

    /**
     * 该场次已分配票量之和（ticket_type.total_stock，含已下架），用于容量下限校验。
     */
    int sumTicketStock(@Param("sessionId") Long sessionId);

    /**
     * 场次下全部未删除票种的余量，供 /availability 使用。
     */
    List<TicketStockVO> selectTicketStocks(@Param("sessionId") Long sessionId);

    /**
     * 修改场次。timeOrVenueChanged 为 true 时附加 booked = 0，
     * 保证「查到无人报名」到「执行更新」之间的窗口内有人报名也不会把票改废。
     *
     * @return 影响行数，0 表示期间状态已变（有人报名或容量不足）
     */
    int updateSession(@Param("id") Long id,
                      @Param("title") String title,
                      @Param("venueId") Long venueId,
                      @Param("venueName") String venueName,
                      @Param("startTime") LocalDateTime startTime,
                      @Param("endTime") LocalDateTime endTime,
                      @Param("capacity") Integer capacity,
                      @Param("status") SessionStatus status,
                      @Param("timeOrVenueChanged") boolean timeOrVenueChanged);

    /** 开放 / 关闭；FINISHED 为终态，条件里挡掉。影响 0 行说明已被置为结束。 */
    int updateStatus(@Param("id") Long id, @Param("status") SessionStatus status);

    /** 逻辑删除；booked = 0 才生效。影响 0 行说明期间有人报名。 */
    int logicDelete(@Param("id") Long id);

    /**
     * 活动已发布时，若活动还没有主场地，用新场次的场地名回填（文档 7.5 第 8 步）。
     */
    int backfillEventVenueName(@Param("eventId") Long eventId, @Param("venueName") String venueName);
}
