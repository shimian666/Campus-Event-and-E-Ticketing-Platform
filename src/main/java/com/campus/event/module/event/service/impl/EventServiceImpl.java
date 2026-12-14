package com.campus.event.module.event.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.query.SortSpec;
import com.campus.event.common.query.SortWhitelist;
import com.campus.event.common.result.PageResult;
import com.campus.event.config.UploadProperties;
import com.campus.event.module.audit.enums.AuditAction;
import com.campus.event.module.audit.service.AuditService;
import com.campus.event.module.event.dto.AgentEventQuery;
import com.campus.event.module.event.dto.EventCreateRequest;
import com.campus.event.module.event.dto.EventQuery;
import com.campus.event.module.event.dto.EventUpdateRequest;
import com.campus.event.module.event.dto.OrganizerEventQuery;
import com.campus.event.module.event.entity.EventInfo;
import com.campus.event.module.event.enums.EventCategory;
import com.campus.event.module.event.enums.EventSortField;
import com.campus.event.module.event.enums.EventStatus;
import com.campus.event.module.event.mapper.EventInfoMapper;
import com.campus.event.module.event.service.EventService;
import com.campus.event.module.event.vo.AgentEventDetailSessionVO;
import com.campus.event.module.event.vo.AgentEventDetailVO;
import com.campus.event.module.event.vo.AgentEventSearchVO;
import com.campus.event.module.event.vo.AgentEventSessionVO;
import com.campus.event.module.event.vo.AgentEventVO;
import com.campus.event.module.event.vo.AgentTicketBriefVO;
import com.campus.event.module.event.vo.EventCreatedVO;
import com.campus.event.module.event.vo.EventDetailVO;
import com.campus.event.module.event.vo.EventListItemVO;
import com.campus.event.module.event.vo.EventSessionVO;
import com.campus.event.module.event.vo.EventSuggestVO;
import com.campus.event.module.event.vo.EventTicketTypeVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 活动服务实现。
 *
 * <p>四组规则集中在这里，Controller 不做任何状态判断：
 * <ul>
 *   <li>可见性：草稿与已取消只有本人/管理员能看详情；公开列表永远只看 PUBLISHED；</li>
 *   <li>可编辑性：DRAFT 全量、PUBLISHED 只改四类文案字段、终态拒绝；</li>
 *   <li>发布校验：五项逐条检查，任一不过给 30004 并说明是哪一项；</li>
 *   <li>取消级联：状态、通知、库存、名额、报名、订单在一个事务里按序完成。</li>
 * </ul>
 */
@Service
public class EventServiceImpl implements EventService {

    private static final int KEYWORD_MAX_LENGTH = 50;
    private static final int SUGGEST_LIMIT = 10;
    private static final int TAGS_MAX_COUNT = 6;
    private static final int MAX_SPAN_DAYS = 30;

    /** 智能体一次最多拿到 10 个活动：再多会挤占上下文，也会诱导模型做无意义的长列表（文档 14.5.1） */
    private static final int AGENT_EVENT_LIMIT = 10;

    /** 模型只允许查询未来 90 天，挡住「把年份算错成 2099」这类幻觉条件（文档 14.5.1） */
    private static final int AGENT_MAX_FUTURE_DAYS = 90;

    private static final SortSpec DEFAULT_SORT = new SortSpec("e.start_time", true);
    private static final SortSpec DEFAULT_ORGANIZER_SORT = new SortSpec("e.created_at", false);

    private final EventInfoMapper eventInfoMapper;
    private final AuditService auditService;
    private final UploadProperties uploadProperties;

    public EventServiceImpl(EventInfoMapper eventInfoMapper,
                            AuditService auditService,
                            UploadProperties uploadProperties) {
        this.eventInfoMapper = eventInfoMapper;
        this.auditService = auditService;
        this.uploadProperties = uploadProperties;
    }

    @Override
    public PageResult<EventListItemVO> page(EventQuery query) {
        SortSpec sort = SortWhitelist.parse(query.getSort(), EventSortField.class, DEFAULT_SORT);

        if (query.getStartDate() != null && query.getEndDate() != null
                && query.getStartDate().isAfter(query.getEndDate())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "startDate 不能晚于 endDate");
        }

        LoginUser user = CurrentUser.get();
        EventStatus status = query.getStatus();
        Long organizerId = null;

        if (user == null || !user.isOrganizerOrAdmin()) {
            // 匿名与参与者：强制只看已发布，且不接受 organizerId
            status = EventStatus.PUBLISHED;
        } else if (user.is(UserRole.ORGANIZER)) {
            // 组织者：查非已发布状态时只能看自己的；不传或传 PUBLISHED 时按公开列表看全部
            organizerId = status != null && status != EventStatus.PUBLISHED ? user.id() : null;
            if (organizerId == null) {
                status = EventStatus.PUBLISHED;
            }
        } else {
            // 管理员：按入参，organizerId 也接受
            organizerId = query.getOrganizerId();
        }

        query.setKeyword(safeKeyword(query.getKeyword()));
        IPage<EventListItemVO> page = eventInfoMapper.selectEventPage(
                PageResult.toPage(query.getPage(), query.getSize()), query, status, organizerId, sort.orderBy());
        return PageResult.of(page);
    }

    @Override
    public EventDetailVO detail(Long id) {
        EventInfo event = eventInfoMapper.selectById(id);
        if (event == null) {
            throw new BizException(ErrorCode.EVENT_NOT_FOUND);
        }

        LoginUser user = CurrentUser.get();
        boolean privileged = user != null
                && (user.isAdmin() || event.getOrganizerId().equals(user.id()));
        if (!privileged
                && (event.getStatus() == EventStatus.DRAFT || event.getStatus() == EventStatus.CANCELLED)) {
            // 不暴露「存在但未发布」
            throw new BizException(ErrorCode.EVENT_NOT_FOUND);
        }

        EventDetailVO vo = new EventDetailVO();
        vo.setId(event.getId());
        vo.setTitle(event.getTitle());
        vo.setCoverUrl(event.getCoverUrl());
        vo.setCategory(event.getCategory());
        vo.setTags(splitTags(event.getTags()));
        vo.setSummary(event.getSummary());
        vo.setDescription(event.getDescription());
        vo.setNotice(event.getNotice());
        vo.setVenueName(event.getVenueName());
        vo.setStartTime(event.getStartTime());
        vo.setEndTime(event.getEndTime());
        vo.setStatus(event.getStatus());
        vo.setOrganizer(eventInfoMapper.selectOrganizer(event.getOrganizerId()));

        // 普通用户只看 OPEN 场次与在售票种；组织者/管理员看全部，便于排查配置问题
        boolean onlyOpen = !privileged;
        List<EventSessionVO> sessions = eventInfoMapper.selectSessions(id, onlyOpen);
        sessions.forEach(s -> s.setRemaining(
                Math.max((s.getCapacity() == null ? 0 : s.getCapacity())
                        - (s.getBooked() == null ? 0 : s.getBooked()), 0)));

        Map<Long, List<EventTicketTypeVO>> ticketsBySession = eventInfoMapper
                .selectTicketTypes(id, onlyOpen).stream()
                .collect(Collectors.groupingBy(EventTicketTypeVO::getSessionId,
                        LinkedHashMap::new, Collectors.toList()));
        sessions.forEach(s -> s.setTicketTypes(ticketsBySession.getOrDefault(s.getId(), List.of())));
        vo.setSessions(sessions);

        if (user != null) {
            vo.setMyRegistration(eventInfoMapper.selectMyRegistration(user.id(), id));
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EventCreatedVO create(EventCreateRequest request) {
        validateTime(request.getStartTime(), request.getEndTime(), true);
        validateCoverUrl(request.getCoverUrl());

        EventInfo event = new EventInfo();
        event.setTitle(request.getTitle().trim());
        event.setCategory(request.getCategory() == null ? EventCategory.LECTURE : request.getCategory());
        event.setCoverUrl(trimToNull(request.getCoverUrl()));
        event.setTags(normalizeTags(request.getTags()));
        event.setSummary(request.getSummary());
        event.setDescription(request.getDescription());
        event.setNotice(request.getNotice());
        event.setVenueName(trimToNull(request.getVenueName()));
        event.setStartTime(request.getStartTime());
        event.setEndTime(request.getEndTime());
        event.setOrganizerId(CurrentUser.id());
        event.setStatus(EventStatus.DRAFT);
        eventInfoMapper.insert(event);

        return new EventCreatedVO(event.getId(), EventStatus.DRAFT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, EventUpdateRequest request) {
        EventInfo event = requireManageable(id);
        EventStatus status = event.getStatus();

        if (status == EventStatus.FINISHED || status == EventStatus.CANCELLED) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "已结束或已取消的活动不可编辑");
        }

        EventInfo patch = new EventInfo();
        patch.setId(id);
        boolean changed = false;

        if (status == EventStatus.PUBLISHED) {
            List<String> denied = deniedFields(event, request);
            if (!denied.isEmpty()) {
                throw new BizException(ErrorCode.EVENT_STATUS_INVALID,
                        "已发布活动不允许修改：" + String.join("、", denied));
            }
            if (request.getCoverUrl() != null) {
                validateCoverUrl(request.getCoverUrl());
                patch.setCoverUrl(trimToNull(request.getCoverUrl()));
                changed = true;
            }
            if (request.getSummary() != null) {
                patch.setSummary(request.getSummary());
                changed = true;
            }
            if (request.getDescription() != null) {
                patch.setDescription(request.getDescription());
                changed = true;
            }
            if (request.getNotice() != null) {
                patch.setNotice(request.getNotice());
                changed = true;
            }
        } else {
            // DRAFT：全量可改。空串表示清空，null 表示这次不改
            LocalDateTime start = request.getStartTime() == null ? event.getStartTime() : request.getStartTime();
            LocalDateTime end = request.getEndTime() == null ? event.getEndTime() : request.getEndTime();
            validateTime(start, end, false);

            if (request.getTitle() != null) {
                patch.setTitle(request.getTitle().trim());
                changed = true;
            }
            if (request.getCategory() != null) {
                patch.setCategory(request.getCategory());
                changed = true;
            }
            if (request.getCoverUrl() != null) {
                validateCoverUrl(request.getCoverUrl());
                patch.setCoverUrl(trimToNull(request.getCoverUrl()));
                changed = true;
            }
            if (request.getTags() != null) {
                patch.setTags(normalizeTags(request.getTags()));
                changed = true;
            }
            if (request.getSummary() != null) {
                patch.setSummary(request.getSummary());
                changed = true;
            }
            if (request.getDescription() != null) {
                patch.setDescription(request.getDescription());
                changed = true;
            }
            if (request.getNotice() != null) {
                patch.setNotice(request.getNotice());
                changed = true;
            }
            if (request.getVenueName() != null) {
                patch.setVenueName(trimToNull(request.getVenueName()));
                changed = true;
            }
            if (request.getStartTime() != null) {
                patch.setStartTime(request.getStartTime());
                changed = true;
            }
            if (request.getEndTime() != null) {
                patch.setEndTime(request.getEndTime());
                changed = true;
            }
        }

        if (changed) {
            eventInfoMapper.updateById(patch);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        EventInfo event = requireManageable(id);
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "仅草稿可发布");
        }
        if (eventInfoMapper.countSessions(id) == 0) {
            throw new BizException(ErrorCode.PUBLISH_CHECK_FAILED, "请先添加至少一个场次");
        }

        String noTicketSession = eventInfoMapper.selectSessionWithoutTickets(id);
        if (noTicketSession != null) {
            throw new BizException(ErrorCode.PUBLISH_CHECK_FAILED,
                    "场次「" + noTicketSession + "」未配置票种");
        }

        int outOfRange = eventInfoMapper.countSessionsOutOfRange(id, event.getStartTime(), event.getEndTime());
        if (outOfRange > 0) {
            throw new BizException(ErrorCode.PUBLISH_CHECK_FAILED, "场次时间超出活动时间范围");
        }

        int rows = eventInfoMapper.updatePublish(id, event.getOrganizerId());
        if (rows == 0) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "活动状态已被修改，请刷新后重试");
        }

        auditService.record(AuditAction.EVENT_PUBLISH, "EVENT", id, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        EventInfo event = requireManageable(id);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "仅已发布的活动可以取消");
        }

        // 先做状态条件更新：两个管理员同时点取消时，只有一笔能进入级联，避免库存被回滚两次
        int rows = eventInfoMapper.updateCancel(id);
        if (rows == 0) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "活动状态已被修改，请刷新后重试");
        }

        // 通知必须赶在报名状态被改写前插入，否则历史上已取消的报名也会被算进来
        eventInfoMapper.insertCancelNotices(id, event.getTitle());
        eventInfoMapper.restoreTicketStock(id);
        eventInfoMapper.restoreSessionBooked(id);
        eventInfoMapper.cancelRegistrations(id);
        eventInfoMapper.closeSessions(id);
        eventInfoMapper.refundPaymentRecords(id);
        int refundedOrders = eventInfoMapper.refundPaidOrders(id);
        eventInfoMapper.cancelPendingOrders(id);

        auditService.record(AuditAction.EVENT_CANCEL, "EVENT", id,
                "{\"refundedOrders\":" + refundedOrders + "}");
        if (refundedOrders > 0) {
            auditService.record(AuditAction.TICKET_REFUND, "EVENT", id,
                    "{\"orders\":" + refundedOrders + "}");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void finish(Long id) {
        EventInfo event = requireManageable(id);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "仅已发布的活动可以结束");
        }

        int rows = eventInfoMapper.updateFinish(id);
        if (rows == 0) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "活动状态已被修改，请刷新后重试");
        }
        eventInfoMapper.finishSessions(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        EventInfo event = requireManageable(id);
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "仅草稿可删除，已发布的活动请改用取消");
        }
        if (eventInfoMapper.countSessions(id) > 0) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "请先删除该活动下的场次");
        }
        if (eventInfoMapper.countRegistrations(id) > 0) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "该活动已有报名，无法删除");
        }

        if (eventInfoMapper.deleteDraft(id) == 0) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "活动状态已被修改，请刷新后重试");
        }
    }

    @Override
    public PageResult<EventListItemVO> myEvents(OrganizerEventQuery query) {
        SortSpec sort = SortWhitelist.parse(query.getSort(), EventSortField.class, DEFAULT_ORGANIZER_SORT);

        EventQuery condition = new EventQuery();
        IPage<EventListItemVO> page = eventInfoMapper.selectEventPage(
                PageResult.toPage(query.getPage(), query.getSize()),
                condition, query.getStatus(), CurrentUser.id(), sort.orderBy());
        return PageResult.of(page);
    }

    @Override
    public List<EventSuggestVO> suggest(String keyword) {
        String kw = safeKeyword(keyword);
        if (kw == null) {
            return List.of();
        }
        return eventInfoMapper.selectSuggest(kw, SUGGEST_LIMIT);
    }

    // ---------- 供 M11 智能体调用（文档 14.5.1、14.5.2） ----------

    @Override
    public AgentEventSearchVO searchForAgent(AgentEventQuery request) {
        LocalDate from = parseAgentDate(request.getDateFrom(), "dateFrom");
        LocalDate to = parseAgentDate(request.getDateTo(), "dateTo");
        if (from != null && to != null && from.isAfter(to)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "dateFrom 不能晚于 dateTo");
        }
        if (to != null && to.isAfter(LocalDate.now().plusDays(AGENT_MAX_FUTURE_DAYS))) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "只能查询未来 " + AGENT_MAX_FUTURE_DAYS + " 天内的活动");
        }

        EventQuery query = new EventQuery();
        query.setKeyword(request.getKeyword());
        query.setCategory(parseAgentCategory(request.getCategory()));
        query.setStartDate(from);
        query.setEndDate(to);
        query.setStatus(EventStatus.PUBLISHED);
        query.setPage(1);
        query.setSize(AGENT_EVENT_LIMIT);
        query.setSort("startTime,asc");

        PageResult<EventListItemVO> page = page(query);
        boolean onlyAvailable = Boolean.TRUE.equals(request.getOnlyAvailable());
        List<EventListItemVO> records = onlyAvailable
                ? page.getRecords().stream()
                .filter(item -> item.getTotalAvailable() != null && item.getTotalAvailable() > 0)
                .toList()
                : page.getRecords();

        Map<Long, List<AgentEventSessionVO>> sessionsByEvent = loadAgentSessions(records);

        AgentEventSearchVO result = new AgentEventSearchVO();
        result.setTotal((int) page.getTotal());
        result.setEvents(records.stream().map(item -> {
            AgentEventVO vo = new AgentEventVO();
            vo.setEventId(item.getId());
            vo.setTitle(item.getTitle());
            vo.setCategory(item.getCategory() == null ? null : item.getCategory().name());
            vo.setStartTime(item.getStartTime());
            vo.setEndTime(item.getEndTime());
            vo.setVenueName(item.getVenueName());
            vo.setMinPrice(item.getMinPrice());
            vo.setRemaining(item.getTotalAvailable());
            vo.setSessions(sessionsByEvent.getOrDefault(item.getId(), List.of()));
            return vo;
        }).toList());
        result.setTip(page.getTotal() > records.size()
                ? "命中 " + page.getTotal() + " 个活动，只返回最近的 " + records.size()
                + " 个，请提示用户缩小关键词、分类或日期范围"
                : "如需查看详情或报名，请调用 getEventDetails 或 createRegistration");
        return result;
    }

    @Override
    public AgentEventDetailVO getDetailForAgent(Long eventId) {
        if (eventId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "eventId 不能为空");
        }

        EventDetailVO detail;
        try {
            detail = detail(eventId);
        } catch (BizException e) {
            // 不存在、草稿、已取消：对模型只有一种说法——没有找到，不得凭记忆编造（B1）
            return agentNotFound("活动不存在或未发布");
        }
        if (detail.getStatus() != EventStatus.PUBLISHED) {
            return agentNotFound("活动不是在发布状态（当前 " + detail.getStatus() + "）");
        }

        AgentEventDetailVO vo = new AgentEventDetailVO();
        vo.setFound(true);
        vo.setEventId(detail.getId());
        vo.setTitle(detail.getTitle());
        vo.setCategory(detail.getCategory() == null ? null : detail.getCategory().name());
        vo.setVenueName(detail.getVenueName());
        vo.setSummary(detail.getSummary());
        vo.setNotice(detail.getNotice());
        vo.setStatus(detail.getStatus().name());
        vo.setSessions(agentSessions(detail.getSessions()));
        return vo;
    }

    /**
     * 一次 IN 查询取齐这批活动的开放场次，避免 10 条活动发 10 次查询。
     */
    private Map<Long, List<AgentEventSessionVO>> loadAgentSessions(List<EventListItemVO> events) {
        List<Long> eventIds = events.stream().map(EventListItemVO::getId).toList();
        if (eventIds.isEmpty()) {
            return Map.of();
        }
        return eventInfoMapper.selectAgentSessions(eventIds).stream()
                .collect(Collectors.groupingBy(AgentEventSessionVO::getEventId,
                        LinkedHashMap::new, Collectors.toList()));
    }

    private List<AgentEventDetailSessionVO> agentSessions(List<EventSessionVO> sessions) {
        if (sessions == null) {
            return List.of();
        }
        return sessions.stream()
                .filter(s -> "OPEN".equals(s.getStatus()))
                .map(s -> {
                    AgentEventDetailSessionVO vo = new AgentEventDetailSessionVO();
                    vo.setSessionId(s.getId());
                    vo.setTitle(s.getTitle());
                    vo.setStartTime(s.getStartTime());
                    vo.setEndTime(s.getEndTime());
                    vo.setRemaining(s.getRemaining());
                    vo.setTicketTypes(s.getTicketTypes() == null
                            ? List.of()
                            : s.getTicketTypes().stream().map(this::toTicketBrief).toList());
                    return vo;
                })
                .toList();
    }

    /**
     * 可售判定三件事一起成立：状态 ON_SALE、有余量、当前时间在售卖窗口内。
     * 只把结论给模型，不给窗口本身——窗口是运营细节，模型没有必要复述。
     */
    private AgentTicketBriefVO toTicketBrief(EventTicketTypeVO ticket) {
        AgentTicketBriefVO brief = new AgentTicketBriefVO();
        brief.setTicketTypeId(ticket.getId());
        brief.setName(ticket.getName());
        brief.setType(ticket.getType());
        brief.setPrice(ticket.getPrice());
        brief.setAvailableStock(ticket.getAvailableStock());

        LocalDateTime now = LocalDateTime.now();
        boolean onSaleStatus = "ON_SALE".equals(ticket.getStatus());
        boolean hasStock = ticket.getAvailableStock() != null && ticket.getAvailableStock() > 0;
        boolean beforeStart = ticket.getSaleStart() != null && now.isBefore(ticket.getSaleStart());
        boolean afterEnd = ticket.getSaleEnd() != null && now.isAfter(ticket.getSaleEnd());

        boolean onSale = onSaleStatus && hasStock && !beforeStart && !afterEnd;
        brief.setOnSale(onSale);
        if (!onSale) {
            brief.setReason(!onSaleStatus ? "已下架" : !hasStock ? "已售罄" : beforeStart ? "未开售" : "已停售");
        }
        return brief;
    }

    private LocalDate parseAgentDate(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + " 必须是 yyyy-MM-dd 格式");
        }
    }

    private EventCategory parseAgentCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return EventCategory.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "category 只能是 LECTURE、CONTEST、SHOW、CLUB");
        }
    }

    private AgentEventDetailVO agentNotFound(String reason) {
        AgentEventDetailVO vo = new AgentEventDetailVO();
        vo.setFound(false);
        vo.setReason(reason);
        return vo;
    }

    /**
     * 管理类接口的统一入口：按 id 查活动并校验归属。
     */
    private EventInfo requireManageable(Long id) {
        EventInfo event = eventInfoMapper.selectById(id);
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
     * 已发布活动里被请求修改、但与当前值不同的字段（文档 6.4.4）。
     */
    private List<String> deniedFields(EventInfo event, EventUpdateRequest request) {
        List<String> denied = new ArrayList<>();
        if (request.getTitle() != null && !request.getTitle().trim().equals(event.getTitle())) {
            denied.add("title");
        }
        if (request.getCategory() != null && request.getCategory() != event.getCategory()) {
            denied.add("category");
        }
        if (request.getTags() != null && !Objects.equals(normalizeTags(request.getTags()), event.getTags())) {
            denied.add("tags");
        }
        if (request.getVenueName() != null
                && !Objects.equals(trimToNull(request.getVenueName()), event.getVenueName())) {
            denied.add("venueName");
        }
        if (request.getStartTime() != null && !request.getStartTime().equals(event.getStartTime())) {
            denied.add("startTime");
        }
        if (request.getEndTime() != null && !request.getEndTime().equals(event.getEndTime())) {
            denied.add("endTime");
        }
        return denied;
    }

    /**
     * 时间三条规则：开始早于结束、间隔不超过 30 天；创建时还要求开始晚于当前时间。
     */
    private void validateTime(LocalDateTime start, LocalDateTime end, boolean mustBeFuture) {
        if (!start.isBefore(end)) {
            throw new BizException(ErrorCode.EVENT_TIME_INVALID, "开始时间必须早于结束时间");
        }
        if (end.isAfter(start.plusDays(MAX_SPAN_DAYS))) {
            throw new BizException(ErrorCode.EVENT_TIME_INVALID, "活动时长不能超过 30 天");
        }
        if (mustBeFuture && !start.isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.EVENT_TIME_INVALID, "开始时间必须晚于当前时间");
        }
    }

    /**
     * 封面地址必须来自 /api/files/upload 的返回（文档 6.4.3），
     * 否则前端可以塞任意外链，图片一旦失效，列表页就会出现破图。
     */
    private void validateCoverUrl(String coverUrl) {
        if (StringUtils.isBlank(coverUrl)) {
            return;
        }
        String prefix = uploadProperties.getUrlPrefix() + "/";
        if (!coverUrl.trim().startsWith(prefix)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "封面地址必须来自上传接口返回的地址");
        }
    }

    /**
     * 标签归一化：按逗号切分、去空、去重（保留首次出现顺序），最多 6 个。
     */
    private String normalizeTags(String tags) {
        if (tags == null) {
            return null;
        }
        LinkedHashSet<String> values = Arrays.stream(tags.split(",", -1))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (values.size() > TAGS_MAX_COUNT) {
            throw new BizException(ErrorCode.PARAM_INVALID, "标签最多 6 个");
        }
        return values.isEmpty() ? null : String.join(",", values);
    }

    private List<String> splitTags(String tags) {
        if (StringUtils.isBlank(tags)) {
            return List.of();
        }
        return Arrays.stream(tags.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String safeKeyword(String keyword) {
        if (StringUtils.isBlank(keyword)) {
            return null;
        }
        String value = keyword.trim();
        return value.length() > KEYWORD_MAX_LENGTH ? value.substring(0, KEYWORD_MAX_LENGTH) : value;
    }

    private String trimToNull(String value) {
        return StringUtils.isBlank(value) ? null : value.trim();
    }
}
