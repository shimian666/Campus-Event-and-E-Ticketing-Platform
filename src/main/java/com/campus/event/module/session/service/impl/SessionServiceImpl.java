package com.campus.event.module.session.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.event.entity.EventInfo;
import com.campus.event.module.event.enums.EventStatus;
import com.campus.event.module.event.mapper.EventInfoMapper;
import com.campus.event.module.session.dto.SessionCreateRequest;
import com.campus.event.module.session.dto.SessionStatusRequest;
import com.campus.event.module.session.dto.SessionUpdateRequest;
import com.campus.event.module.session.entity.EventSession;
import com.campus.event.module.session.enums.SessionStatus;
import com.campus.event.module.session.mapper.SessionMapper;
import com.campus.event.module.session.service.SessionService;
import com.campus.event.module.session.vo.SessionAvailabilityVO;
import com.campus.event.module.session.vo.SessionCreatedVO;
import com.campus.event.module.session.vo.SessionVO;
import com.campus.event.module.session.vo.TicketStockVO;
import com.campus.event.module.venue.entity.Venue;
import com.campus.event.module.venue.mapper.VenueMapper;
import com.campus.event.module.venue.vo.VenueConflictVO;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 场次服务实现。
 *
 * <p>文档第 7 章的两条技术要点落在这里：
 * <ul>
 *   <li>场地冲突检测用半开区间 {@code start < otherEnd AND end > otherStart}，
 *       与 M2 的预检 SQL 同一口径，命中后把冲突场次放进 data 一起返回（30006）；</li>
 *   <li>所有写入都是条件更新，WHERE 里带 booked 约束，影响 0 行即视为并发冲突。
 *       不用「先查后改」：查与改之间的窗口足够一次报名进来。</li>
 * </ul>
 *
 * <p>权限口径：维护类接口是「ORGANIZER 本人 / ADMIN」，判定在 {@link #requireManageable}；
 * 读接口区分「公开可见」与「仅本人可见」两种，判定在 {@link #loadEventForRead}。
 */
@Service
public class SessionServiceImpl implements SessionService {

    /** 单场时长上限（文档 7.4.1） */
    private static final int MAX_SESSION_HOURS = 12;

    private final SessionMapper sessionMapper;
    private final EventInfoMapper eventInfoMapper;
    private final VenueMapper venueMapper;

    public SessionServiceImpl(SessionMapper sessionMapper,
                              EventInfoMapper eventInfoMapper,
                              VenueMapper venueMapper) {
        this.sessionMapper = sessionMapper;
        this.eventInfoMapper = eventInfoMapper;
        this.venueMapper = venueMapper;
    }

    @Override
    public List<SessionVO> listByEvent(Long eventId) {
        EventView view = loadEventForRead(eventId);
        if (view == null) {
            throw new BizException(ErrorCode.EVENT_NOT_FOUND);
        }

        // 与活动详情（文档 6.4.2）同一口径：普通用户只看 OPEN，组织者与管理员看全部
        boolean onlyOpen = !view.privileged();
        List<EventSession> sessions = sessionMapper.selectList(Wrappers.<EventSession>lambdaQuery()
                .eq(EventSession::getEventId, eventId)
                .eq(onlyOpen, EventSession::getStatus, SessionStatus.OPEN)
                .orderByAsc(EventSession::getStartTime)
                .orderByAsc(EventSession::getId));

        String eventTitle = view.event().getTitle();
        return sessions.stream().map(s -> SessionVO.of(s, eventTitle)).toList();
    }

    @Override
    public SessionVO detail(Long id) {
        EventSession session = requireSession(id);
        // 草稿与已取消活动的场次不对外暴露，统一按「场次不存在」处理，避免暴露活动存在
        EventView view = loadEventForRead(session.getEventId());
        if (view == null) {
            throw new BizException(ErrorCode.SESSION_NOT_FOUND);
        }
        return SessionVO.of(session, view.event().getTitle());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SessionCreatedVO create(Long eventId, SessionCreateRequest request) {
        EventInfo event = requireManageable(eventId);
        ensureEventWritable(event);
        validateTime(request.getStartTime(), request.getEndTime(), event);

        Venue venue = request.getVenueId() == null ? null : requireVenue(request.getVenueId());
        if (venue != null) {
            validateVenueCapacity(request.getCapacity(), venue);
        }

        SessionStatus status = request.getStatus() == null ? SessionStatus.OPEN : request.getStatus();
        if (status == SessionStatus.FINISHED) {
            throw new BizException(ErrorCode.PARAM_INVALID, "场次状态只能设为 OPEN 或 CLOSED");
        }

        // 冲突检测必须在插入前、同一事务内完成；已知限制是两个请求同时建同一场地同一时段
        // 仍可能都通过（文档 7.4.2 标注为课程项目接受的人工竞态）
        ensureNoConflict(request.getVenueId(), request.getStartTime(), request.getEndTime(), null);

        EventSession session = new EventSession();
        session.setEventId(eventId);
        session.setTitle(request.getTitle().trim());
        session.setVenueId(request.getVenueId());
        session.setVenueName(venue == null ? null : venue.getName());
        session.setStartTime(request.getStartTime());
        session.setEndTime(request.getEndTime());
        session.setCapacity(request.getCapacity());
        session.setBooked(0);
        session.setStatus(status);
        session.setVersion(0);
        sessionMapper.insert(session);

        // 已发布活动新增的场次立刻对学生可见；此时若活动还没有主场地，用它回填，列表页不用再 JOIN
        boolean published = event.getStatus() == EventStatus.PUBLISHED;
        if (published && venue != null) {
            sessionMapper.backfillEventVenueName(eventId, venue.getName());
        }
        return new SessionCreatedVO(session.getId(), published);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SessionUpdateRequest request) {
        EventSession session = requireSession(id);
        EventInfo event = requireManageable(session.getEventId());
        ensureEventWritable(event);
        if (session.getStatus() == SessionStatus.FINISHED) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "已结束的场次不可修改");
        }

        int booked = nullSafe(session.getBooked());

        String title = request.getTitle() == null ? session.getTitle() : request.getTitle().trim();
        if (title.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "场次名称不能为空");
        }

        LocalDateTime start = request.getStartTime() == null ? session.getStartTime() : request.getStartTime();
        LocalDateTime end = request.getEndTime() == null ? session.getEndTime() : request.getEndTime();

        // clearVenue 与 venueId 语义互斥：一个要清空，一个要换成另一个场地，同时传说明前端状态错了
        if (request.isClearVenue() && request.getVenueId() != null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "clearVenue 与 venueId 不能同时传");
        }
        Long venueId = request.isClearVenue()
                ? null
                : (request.getVenueId() == null ? session.getVenueId() : request.getVenueId());

        boolean timeChanged = !start.equals(session.getStartTime()) || !end.equals(session.getEndTime());
        boolean venueChanged = !Objects.equals(venueId, session.getVenueId());
        if (booked > 0 && (timeChanged || venueChanged)) {
            // 票是绑在「这一场的这个时间」上的，改了等于让已报名的票失效（文档 7.4.3）
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID,
                    "该场次已有 " + booked + " 人报名，不可修改时间与场地，请关闭后新建场次");
        }

        Venue venue = venueId == null ? null : requireVenue(venueId);
        if (timeChanged) {
            validateTime(start, end, event);
        }
        if (timeChanged || venueChanged) {
            ensureNoConflict(venueId, start, end, id);
        }

        // 顺序不能反：已报名数是用户视角的硬约束（文档 TC-17 要求 30002 并说明当前人数），
        // 票量分配是可再调整的运营值。先判票量会把「有人已报名」的情况报成 40006，提示错位。
        int capacity = request.getCapacity() == null ? nullSafe(session.getCapacity()) : request.getCapacity();
        if (capacity < booked) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID,
                    "容量不能小于已报名人数（" + booked + " 人）");
        }
        int allocated = sessionMapper.sumTicketStock(id);
        if (capacity < allocated) {
            throw new BizException(ErrorCode.STOCK_OVER_CAPACITY,
                    "该场次已分配票量 " + allocated + " 张，容量不能小于该值");
        }
        if (venue != null) {
            validateVenueCapacity(capacity, venue);
        }

        SessionStatus status = request.getStatus() == null ? session.getStatus() : request.getStatus();
        if (status == SessionStatus.FINISHED) {
            throw new BizException(ErrorCode.PARAM_INVALID, "场次状态只能设为 OPEN 或 CLOSED");
        }

        String venueName = venue == null ? null : venue.getName();
        int rows = sessionMapper.updateSession(id, title, venueId, venueName, start, end,
                capacity, status, timeChanged || venueChanged);
        if (rows == 0) {
            // 查到写入之间有人报名，或容量被顶到新值之上：重新读一次把真实人数告诉用户
            EventSession latest = sessionMapper.selectById(id);
            int current = latest == null ? booked : nullSafe(latest.getBooked());
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID,
                    "场次已被并发修改（期间有人报名，当前已报名 " + current + " 人），请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        EventSession session = requireSession(id);
        EventInfo event = requireManageable(session.getEventId());

        if (session.getStatus() == SessionStatus.FINISHED) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "已结束的场次不可删除");
        }

        int booked = nullSafe(session.getBooked());
        if (booked > 0) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID,
                    "该场次已有 " + booked + " 人报名，无法删除");
        }

        // 已发布活动必须留至少一个场次，否则详情页会没有可报名的入口（文档 7.2）
        if (event.getStatus() == EventStatus.PUBLISHED) {
            Long total = sessionMapper.selectCount(Wrappers.<EventSession>lambdaQuery()
                    .eq(EventSession::getEventId, event.getId()));
            if (total != null && total <= 1) {
                throw new BizException(ErrorCode.EVENT_STATUS_INVALID,
                        "已发布活动至少保留一个场次，可先关闭该场次");
            }
        }

        if (sessionMapper.logicDelete(id) == 0) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID,
                    "该场次已有人报名，无法删除");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, SessionStatusRequest request) {
        SessionStatus target = request.getStatus();
        if (target == SessionStatus.FINISHED) {
            throw new BizException(ErrorCode.PARAM_INVALID, "场次状态只能设为 OPEN 或 CLOSED");
        }

        EventSession session = requireSession(id);
        EventInfo event = requireManageable(session.getEventId());
        if (event.getStatus() == EventStatus.FINISHED || event.getStatus() == EventStatus.CANCELLED) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "活动已结束或已取消，不可更改场次状态");
        }
        if (session.getStatus() == SessionStatus.FINISHED) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "已结束的场次不可再开放");
        }
        if (session.getStatus() == target) {
            return;
        }

        if (sessionMapper.updateStatus(id, target) == 0) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID,
                    "场次状态已被并发修改（可能已结束），请刷新后重试");
        }
    }

    @Override
    public SessionAvailabilityVO availability(Long id) {
        // 文档 7.3：余量接口要求登录，未登录在这里拿 20001（拦截器也拦了一道）
        CurrentUser.require();

        EventSession session = requireSession(id);
        EventView view = loadEventForRead(session.getEventId());
        if (view == null) {
            throw new BizException(ErrorCode.SESSION_NOT_FOUND);
        }

        List<TicketStockVO> tickets = sessionMapper.selectTicketStocks(id);
        int capacity = nullSafe(session.getCapacity());
        int booked = nullSafe(session.getBooked());

        SessionAvailabilityVO vo = new SessionAvailabilityVO();
        vo.setSessionId(session.getId());
        vo.setEventId(session.getEventId());
        vo.setEventTitle(view.event().getTitle());
        vo.setTitle(session.getTitle());
        vo.setStartTime(session.getStartTime());
        vo.setEndTime(session.getEndTime());
        vo.setStatus(session.getStatus());
        vo.setCapacity(capacity);
        vo.setBooked(booked);
        vo.setRemaining(Math.max(capacity - booked, 0));
        vo.setTicketTypes(tickets);
        return vo;
    }

    // ---------- 校验 ----------

    /**
     * 时间三条规则：开始早于结束、单场不超过 12 小时、落在活动时间范围内（文档 7.4.1）。
     */
    private void validateTime(LocalDateTime start, LocalDateTime end, EventInfo event) {
        if (!start.isBefore(end)) {
            throw new BizException(ErrorCode.EVENT_TIME_INVALID, "开始时间必须早于结束时间");
        }
        if (Duration.between(start, end).compareTo(Duration.ofHours(MAX_SESSION_HOURS)) > 0) {
            throw new BizException(ErrorCode.EVENT_TIME_INVALID, "单场时长不能超过 " + MAX_SESSION_HOURS + " 小时");
        }
        // 场次越界会出现「活动已结束但场次还没开始」的矛盾展示，必须在这里挡住（文档 6.1）
        if (start.isBefore(event.getStartTime()) || end.isAfter(event.getEndTime())) {
            throw new BizException(ErrorCode.EVENT_TIME_INVALID, "场次时间必须落在活动时间范围内");
        }
    }

    /**
     * 名额不能超过场地额定容量。venue.capacity = 0 表示未登记，此时不设上限（文档 5.4.2）。
     */
    private void validateVenueCapacity(int capacity, Venue venue) {
        int venueCapacity = venue.getCapacity() == null ? 0 : venue.getCapacity();
        if (venueCapacity > 0 && capacity > venueCapacity) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "场次名额不能超过场地「" + venue.getName() + "」的容量（" + venueCapacity + " 人）");
        }
    }

    /**
     * 场地时段冲突（文档 7.4.2）。venueId 为空（线上活动）直接跳过。
     * 命中后把冲突场次放进 data，前端可以列出「与哪一场撞了」。
     */
    private void ensureNoConflict(Long venueId, LocalDateTime start, LocalDateTime end, Long excludeSessionId) {
        if (venueId == null) {
            return;
        }
        List<VenueConflictVO> conflicts = sessionMapper.selectConflicts(venueId, start, end, excludeSessionId);
        if (!conflicts.isEmpty()) {
            throw BizException.withData(ErrorCode.SESSION_CONFLICT, conflicts);
        }
    }

    private void ensureEventWritable(EventInfo event) {
        if (event.getStatus() == EventStatus.FINISHED || event.getStatus() == EventStatus.CANCELLED) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "已结束或已取消的活动不可维护场次");
        }
    }

    // ---------- 读取与权限 ----------

    private EventSession requireSession(Long id) {
        EventSession session = sessionMapper.selectById(id);
        if (session == null) {
            throw new BizException(ErrorCode.SESSION_NOT_FOUND);
        }
        return session;
    }

    private Venue requireVenue(Long id) {
        Venue venue = venueMapper.selectById(id);
        if (venue == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "所选场地不存在或已删除");
        }
        return venue;
    }

    /**
     * 维护类接口的统一入口：活动必须存在，且当前用户是组织者本人或管理员（文档 7.5 第 3 步）。
     */
    private EventInfo requireManageable(Long eventId) {
        EventInfo event = eventInfoMapper.selectById(eventId);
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
     * 读接口的可见性判定，返回 null 表示「对外等同于不存在」：
     * 草稿与已取消的活动只有组织者本人与管理员能看（文档 6.4.2、7.3 的「匿名（公开活动）」）。
     */
    private EventView loadEventForRead(Long eventId) {
        EventInfo event = eventInfoMapper.selectById(eventId);
        if (event == null) {
            return null;
        }
        LoginUser user = CurrentUser.get();
        boolean privileged = user != null
                && (user.isAdmin() || event.getOrganizerId().equals(user.id()));
        if (!privileged && (event.getStatus() == EventStatus.DRAFT || event.getStatus() == EventStatus.CANCELLED)) {
            return null;
        }
        return new EventView(event, privileged);
    }

    private int nullSafe(Integer value) {
        return value == null ? 0 : value;
    }

    /** 已加载的活动 + 当前请求是否具备管理视角，两者一起用免得二次判断 */
    private record EventView(EventInfo event, boolean privileged) {
    }
}
