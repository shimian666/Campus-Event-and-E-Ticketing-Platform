package com.campus.event.module.registration.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.common.constant.BizConstants;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.util.Masker;
import com.campus.event.common.util.TicketCodeGenerator;
import com.campus.event.config.CheckinProperties;
import com.campus.event.module.event.enums.EventStatus;
import com.campus.event.module.notice.enums.NoticeType;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.registration.dto.EventRegistrationQuery;
import com.campus.event.module.registration.dto.MyRegistrationQuery;
import com.campus.event.module.registration.dto.RegistrationCreateRequest;
import com.campus.event.module.registration.entity.Registration;
import com.campus.event.module.registration.enums.RegistrationScope;
import com.campus.event.module.registration.enums.RegistrationStatus;
import com.campus.event.module.registration.mapper.RegistrationMapper;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.AgentConflictVO;
import com.campus.event.module.registration.vo.AgentMyRegistrationVO;
import com.campus.event.module.registration.vo.AgentRegistrationPreviewVO;
import com.campus.event.module.registration.vo.AgentRegistrationVO;
import com.campus.event.module.registration.vo.BookingContextVO;
import com.campus.event.module.registration.vo.CancelResultVO;
import com.campus.event.module.registration.vo.CheckinRecordVO;
import com.campus.event.module.registration.vo.CheckinTicketVO;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import com.campus.event.module.registration.vo.MyRegistrationItemVO;
import com.campus.event.module.registration.vo.RegistrationCreatedVO;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.module.registration.vo.TicketVO;
import com.campus.event.module.registration.vo.UserIdentityVO;
import com.campus.event.module.session.enums.SessionStatus;
import com.campus.event.module.ticket.enums.TicketTypeKind;
import com.campus.event.module.ticket.service.TicketService;
import com.campus.event.module.ticket.vo.TicketSnapshotVO;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 报名与电子票实现（文档第 9 章）。
 *
 * <p>四个技术要点落在这里：
 * <ul>
 *   <li>报名是一个事务：幂等预检 → 场次与票种校验 → 扣库存 → 占名额 → 写报名 → 写通知，
 *       顺序与文档 9.5 完全一致。先扣库存再占名额，让两条 UPDATE 以固定顺序拿锁，避免死锁；</li>
 *   <li>并发重复报名由数据库兜底：uk_reg_idempotency 命中则返回首次结果，
 *       uk_reg_user_active_session 命中则 50001；应用层的提前查询只为了提示更早、更清楚；</li>
 *   <li>事务边界用 {@link TransactionTemplate} 而不是 @Transactional：这样
 *       DuplicateKeyException 可以在事务回滚之后被捕获，再回查首次结果原样返回。
 *       @Transactional 方法内部抛出即回滚，catch 到的时候事务已经不可用；</li>
 *   <li>可取消 / 可签到只在本类计算（文档 9.7），接口、M8、M11 共用同一口径。</li>
 * </ul>
 */
@Service
public class RegistrationServiceImpl implements RegistrationService {

    /** 票码与单号的撞键重试上限（文档 9.4.2） */
    private static final int CODE_RETRY = 3;

    /** 二维码边长与纠错级别，与文档 9.4.5 一致 */
    private static final int QRCODE_SIZE = 300;

    /** 幂等键上限，与 registration.idempotency_key 的 VARCHAR(64) 一致 */
    private static final int IDEMPOTENCY_KEY_MAX = 64;

    /** 名单搜索关键词上限，防止把超长串拼进 LIKE */
    private static final int KEYWORD_MAX = 50;

    private final RegistrationMapper registrationMapper;
    private final TicketService ticketService;
    private final NoticeService noticeService;
    private final TicketCodeGenerator codeGenerator;
    private final CheckinProperties checkinProperties;
    private final TransactionTemplate transactionTemplate;

    public RegistrationServiceImpl(RegistrationMapper registrationMapper,
                                   TicketService ticketService,
                                   NoticeService noticeService,
                                   TicketCodeGenerator codeGenerator,
                                   CheckinProperties checkinProperties,
                                   PlatformTransactionManager transactionManager) {
        this.registrationMapper = registrationMapper;
        this.ticketService = ticketService;
        this.noticeService = noticeService;
        this.codeGenerator = codeGenerator;
        this.checkinProperties = checkinProperties;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public RegistrationCreatedVO create(RegistrationCreateRequest request, String idempotencyKey) {
        LoginUser user = CurrentUser.require();
        String key = requireIdempotencyKey(idempotencyKey);

        // 幂等预检：命中就原样返回首次结果，文案注明原因（文档 9.5 第 5 步）
        Registration existing = registrationMapper.selectByIdempotencyKey(key);
        if (existing != null) {
            return createdOf(existing.getId());
        }

        try {
            return transactionTemplate.execute(status -> doCreate(user, request, key));
        } catch (IdempotentReplay replay) {
            // 并发重复提交在插入那一刻才撞上唯一键，事务已回滚，回查首次结果
            Registration first = registrationMapper.selectByIdempotencyKey(key);
            if (first == null) {
                throw new BizException(ErrorCode.DUPLICATE_REQUEST);
            }
            return createdOf(first.getId());
        } catch (DuplicateKeyException e) {
            throw mapDuplicate(e);
        }
    }

    /**
     * 报名事务主体。任何一步失败都抛异常让整笔回滚，不会留下「扣了库存但没有报名」的孤儿数据。
     */
    private RegistrationCreatedVO doCreate(LoginUser user, RegistrationCreateRequest request, String key) {
        BookingContextVO context = requireOpenContext(request.getSessionId());

        // 票种的可售校验与票面快照由 M5 给出，这里不重复判断售卖窗口与余票
        TicketSnapshotVO ticket = ticketService.requireBookable(request.getTicketTypeId(), request.getSessionId());
        if (ticket.type() == TicketTypeKind.PAID) {
            throw BizException.withData(ErrorCode.TICKET_REQUIRES_PAYMENT, Map.of("orderPath", "/api/orders"));
        }
        verifyRealName(ticket.type(), request, user.id());

        // 提前给出 50001，让正常路径的提示比唯一键冲突更清楚；并发下仍由唯一索引兜底
        if (registrationMapper.selectActiveByUserAndSession(user.id(), request.getSessionId()) != null) {
            throw new BizException(ErrorCode.ALREADY_REGISTERED);
        }

        ticketService.decreaseStock(request.getTicketTypeId());
        if (registrationMapper.bookSeat(request.getSessionId()) == 0) {
            // 名额已满或场次被并发关闭，两者对用户是同一句提示（文档 9.5 第 11 步）
            throw new BizException(ErrorCode.SESSION_CLOSED, "该场次名额已满或已关闭，请稍后重试");
        }

        Registration saved = insertRegistration(user.id(), context, ticket, key);

        noticeService.notify(user.id(), context.getEventId(), NoticeType.REGISTER_SUCCESS,
                "报名成功",
                "你已成功报名「" + nullSafe(context.getEventTitle()) + "」" + nullSafe(context.getSessionTitle()));

        return createdOf(saved.getId());
    }

    /**
     * 插入报名，票码与单号撞唯一键时重新取号，最多 3 次（文档 9.4.2）。
     * 撞到幂等键与「同一用户同一场次」两个业务唯一键时，直接转成对应的业务结果。
     */
    private Registration insertRegistration(Long userId, BookingContextVO context,
                                            TicketSnapshotVO ticket, String key) {
        BigDecimal amount = ticket.price() == null ? BigDecimal.ZERO : ticket.price();
        return insertWithRetry(userId, context.getEventId(), context.getSessionId(), ticket.id(), amount, key);
    }

    /**
     * 新记录的公共插入逻辑：票码与单号撞唯一键时重新取号，最多 3 次（文档 9.4.2）。
     * 撞到幂等键与「同一用户同一场次」两个业务唯一键时，直接转成对应的业务结果。
     */
    private Registration insertWithRetry(Long userId, Long eventId, Long sessionId,
                                         Long ticketId, BigDecimal amount, String key) {
        LocalDate today = LocalDate.now();
        DuplicateKeyException last = null;
        for (int attempt = 1; attempt <= CODE_RETRY; attempt++) {
            Registration registration = new Registration();
            registration.setRegistrationNo(codeGenerator.registrationNo(
                    () -> registrationMapper.countByDay(today)));
            registration.setTicketCode(codeGenerator.ticketCode());
            registration.setUserId(userId);
            registration.setEventId(eventId);
            registration.setSessionId(sessionId);
            registration.setTicketId(ticketId);
            registration.setQuantity(1);
            registration.setAmount(amount);
            registration.setStatus(RegistrationStatus.REGISTERED);
            registration.setIdempotencyKey(key);

            try {
                registrationMapper.insert(registration);
                return registration;
            } catch (DuplicateKeyException e) {
                if (hitIndex(e, "uk_reg_idempotency")) {
                    throw new IdempotentReplay();
                }
                if (hitIndex(e, "uk_reg_user_active_session")) {
                    throw new BizException(ErrorCode.ALREADY_REGISTERED);
                }
                if (!hitIndex(e, "uk_reg_ticket_code") && !hitIndex(e, "uk_reg_no")) {
                    throw e;
                }
                last = e;
            }
        }
        throw last;
    }

    @Override
    public PageResult<MyRegistrationItemVO> myTickets(MyRegistrationQuery query) {
        LoginUser user = CurrentUser.require();
        RegistrationStatus status = parseStatus(query.getStatus());
        RegistrationScope scope = RegistrationScope.parse(query.getScope());

        IPage<MyRegistrationItemVO> page = registrationMapper.selectMyPage(
                PageResult.toPage(query.getPage(), query.getSize()),
                user.id(), status, scope.name());
        page.getRecords().forEach(this::applyFlags);
        return PageResult.of(page);
    }

    @Override
    public RegistrationDetailVO detail(Long id) {
        RegistrationDetailVO detail = requireDetail(id);
        requireVisible(detail);
        applyFlags(detail);
        return detail;
    }

    @Override
    public TicketVO ticket(Long id) {
        RegistrationDetailVO detail = requireValidTicket(id);
        UserIdentityVO identity = registrationMapper.selectUserIdentity(detail.getUserId());

        TicketVO vo = new TicketVO();
        vo.setRegistrationId(detail.getId());
        vo.setRegistrationNo(detail.getRegistrationNo());
        vo.setTicketCode(detail.getTicketCode());
        vo.setHolderName(maskName(identity == null ? null : identity.getRealName()));
        vo.setEventTitle(detail.getEventTitle());
        vo.setSessionTitle(detail.getSessionTitle());
        vo.setVenueName(detail.getVenueName());
        vo.setStartTime(detail.getStartTime());
        vo.setEndTime(detail.getEndTime());
        vo.setTicketTypeName(detail.getTicketTypeName());
        vo.setStatus(detail.getStatus());
        vo.setNotice(detail.getEventNotice());
        vo.setQrcodeUrl("/api/registrations/" + detail.getId() + "/qrcode");
        return vo;
    }

    @Override
    public byte[] qrcode(Long id) {
        RegistrationDetailVO detail = requireValidTicket(id);
        return renderQrCode(detail.getTicketCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CancelResultVO cancel(Long id) {
        LoginUser user = CurrentUser.require();
        RegistrationDetailVO detail = requireDetail(id);

        boolean owner = Objects.equals(user.id(), detail.getUserId());
        if (!owner && !user.isAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        // 幂等：已取消直接返回，不当作错误（文档 3.5）
        if (detail.getStatus() == RegistrationStatus.CANCELLED) {
            return CancelResultVO.unchanged(id, detail.getStatus());
        }
        if (detail.getStatus() == RegistrationStatus.CHECKED_IN) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "已签到的票不支持取消");
        }
        if (detail.getStatus() == RegistrationStatus.REFUNDED) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "该票已退票，无法再次取消");
        }
        requireCancellable(detail);

        Long targetUserId = owner ? user.id() : detail.getUserId();
        if (registrationMapper.cancel(id, targetUserId) == 0) {
            // 校验到写入之间状态被改（并发签到或重复点击），按最新状态决定结果
            RegistrationDetailVO latest = requireDetail(id);
            if (latest.getStatus() == RegistrationStatus.CANCELLED) {
                return CancelResultVO.unchanged(id, latest.getStatus());
            }
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID);
        }

        boolean releasedSeat = registrationMapper.releaseSeat(detail.getSessionId()) > 0;
        ticketService.increaseStock(detail.getTicketId());

        noticeService.notify(detail.getUserId(), detail.getEventId(), NoticeType.EVENT_CHANGED,
                "取消报名成功",
                "你已取消「" + nullSafe(detail.getEventTitle()) + "」" + nullSafe(detail.getSessionTitle())
                        + " 的报名，名额与余票已释放。");

        CancelResultVO vo = new CancelResultVO();
        vo.setId(id);
        vo.setStatus(RegistrationStatus.CANCELLED);
        vo.setChanged(true);
        vo.setReleasedStock(true);
        vo.setReleasedSeat(releasedSeat);
        return vo;
    }

    @Override
    public PageResult<EventRegistrationItemVO> eventRegistrations(Long eventId, EventRegistrationQuery query) {
        LoginUser user = CurrentUser.require();
        Long organizerId = registrationMapper.selectOrganizerId(eventId);
        if (organizerId == null) {
            throw new BizException(ErrorCode.EVENT_NOT_FOUND);
        }
        if (!user.isAdmin() && !Objects.equals(organizerId, user.id())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        IPage<EventRegistrationItemVO> page = registrationMapper.selectEventPage(
                PageResult.toPage(query.getPage(), query.getSize()),
                eventId, query.getSessionId(), parseStatus(query.getStatus()), normalizeKeyword(query.getKeyword()));

        page.getRecords().forEach(item -> {
            item.setStudentNo(maskStudentNo(item.getStudentNo()));
            item.setPhone(Masker.phone(item.getPhone()));
        });
        return PageResult.of(page);
    }

    @Override
    public List<CheckinRecordVO> checkinRecords(Long id) {
        RegistrationDetailVO detail = requireDetail(id);
        requireVisible(detail);
        return registrationMapper.selectCheckinRecords(id);
    }

    // ---------- 供 M7 调用（文档第 10 章） ----------

    @Override
    public RegistrationCreatedVO createForPaidOrder(Long userId, Long sessionId, Long ticketTypeId,
                                                    BigDecimal amount, String idempotencyKey) {
        String key = requireIdempotencyKey(idempotencyKey);

        // 回调重放时同一幂等键已经建过报名，直接返回首次结果
        Registration existing = registrationMapper.selectByIdempotencyKey(key);
        if (existing != null) {
            return createdOf(existing.getId());
        }

        try {
            return transactionTemplate.execute(status ->
                    doCreatePaid(userId, sessionId, ticketTypeId, amount, key));
        } catch (IdempotentReplay replay) {
            Registration first = registrationMapper.selectByIdempotencyKey(key);
            if (first == null) {
                throw new BizException(ErrorCode.DUPLICATE_REQUEST);
            }
            return createdOf(first.getId());
        } catch (DuplicateKeyException e) {
            throw mapDuplicate(e);
        }
    }

    /**
     * 支付成功后的报名事务（文档 10.4.2 第 4 步）。
     *
     * <p>与 {@link #doCreate} 的唯一区别是不碰库存与名额：下单时已经扣过，
     * 这里再扣一次就会把库存扣成负数，是最容易复现的重复扣减缺陷。
     */
    private RegistrationCreatedVO doCreatePaid(Long userId, Long sessionId, Long ticketTypeId,
                                               BigDecimal amount, String key) {
        BookingContextVO context = requireOpenContext(sessionId);

        if (registrationMapper.selectActiveByUserAndSession(userId, sessionId) != null) {
            throw new BizException(ErrorCode.ALREADY_REGISTERED);
        }

        BigDecimal paidAmount = amount == null ? BigDecimal.ZERO : amount;
        Registration saved = insertWithRetry(userId, context.getEventId(), sessionId, ticketTypeId, paidAmount, key);

        noticeService.notify(userId, context.getEventId(), NoticeType.REGISTER_SUCCESS,
                "报名成功",
                "你已成功报名「" + nullSafe(context.getEventTitle()) + "」" + nullSafe(context.getSessionTitle()));

        return createdOf(saved.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRefunded(Long registrationId) {
        if (registrationMapper.refund(registrationId) == 0) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "该报名当前状态不可退票");
        }
    }

    @Override
    public boolean hasActiveRegistration(Long sessionId) {
        LoginUser user = CurrentUser.require();
        return registrationMapper.selectActiveByUserAndSession(user.id(), sessionId) != null;
    }

    // ---------- 供 M8 调用（文档 11.4.2） ----------

    @Override
    public CheckinTicketVO findByTicketCode(String ticketCode) {
        String code = trimToNull(ticketCode);
        return code == null ? null : registrationMapper.selectCheckinTicketByCode(code);
    }

    @Override
    public CheckinTicketVO findByRegistrationId(Long registrationId) {
        return registrationId == null ? null : registrationMapper.selectCheckinTicketById(registrationId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markCheckedIn(Long registrationId) {
        return registrationMapper.markCheckedIn(registrationId) > 0;
    }

    // ---------- 供 M11 智能体调用（文档 14.5.4、14.5.5） ----------

    @Override
    public AgentRegistrationPreviewVO previewRegister(Long sessionId, Long ticketTypeId) {
        LoginUser user = CurrentUser.require();
        if (user.role() == UserRole.CHECKER) {
            // 核验员只负责扫码，报名会产生「自己给自己检票」的利益冲突（文档 2.3）
            throw new BizException(ErrorCode.FORBIDDEN, "核验员账号不能报名");
        }
        if (sessionId == null || ticketTypeId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "sessionId 与 ticketTypeId 都不能为空");
        }

        BookingContextVO context = requireOpenContext(sessionId);
        TicketSnapshotVO ticket = ticketService.requireBookable(ticketTypeId, sessionId);
        if (ticket.type() == TicketTypeKind.PAID) {
            throw BizException.withData(ErrorCode.TICKET_REQUIRES_PAYMENT, Map.of("orderPath", "/api/orders"));
        }
        if (ticket.type() == TicketTypeKind.REALNAME) {
            // 智能体拿不到姓名与学号，也不应该代替用户填写实名信息
            throw new BizException(ErrorCode.PARAM_INVALID, "实名票需要在活动详情页填写实名信息后报名");
        }
        if (registrationMapper.selectActiveByUserAndSession(user.id(), sessionId) != null) {
            throw new BizException(ErrorCode.ALREADY_REGISTERED);
        }

        int remaining = nullSafe(context.getCapacity()) - nullSafe(context.getBooked());
        if (remaining <= 0) {
            throw new BizException(ErrorCode.SESSION_CLOSED, "该场次名额已满，请稍后重试");
        }

        AgentRegistrationPreviewVO vo = new AgentRegistrationPreviewVO();
        vo.setEventId(context.getEventId());
        vo.setEventTitle(context.getEventTitle());
        vo.setSessionId(context.getSessionId());
        vo.setSessionTitle(context.getSessionTitle());
        vo.setStartTime(context.getStartTime());
        vo.setVenueName(context.getVenueName());
        vo.setTicketTypeId(ticket.id());
        vo.setTicketTypeName(ticket.name());
        vo.setTicketType(ticket.type().name());
        vo.setAmount(ticket.price() == null ? BigDecimal.ZERO : ticket.price());
        return vo;
    }

    @Override
    public AgentMyRegistrationVO listMine(String dateFrom, String dateTo) {
        Long userId = CurrentUser.id();
        LocalDate from = parseAgentDate(dateFrom, "dateFrom");
        LocalDate to = parseAgentDate(dateTo, "dateTo");
        if (from != null && to != null && from.isAfter(to)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "dateFrom 不能晚于 dateTo");
        }

        List<AgentRegistrationVO> items = registrationMapper.selectMineForAgent(userId, from, to);
        markConflicts(items);

        AgentMyRegistrationVO vo = new AgentMyRegistrationVO();
        vo.setCount(items.size());
        vo.setItems(items);
        return vo;
    }

    @Override
    public AgentConflictVO checkConflict(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "候选时间不能为空");
        }
        if (!start.isBefore(end)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "候选开始时间必须早于结束时间");
        }
        return registrationMapper.selectOverlap(CurrentUser.id(), start, end);
    }

    /**
     * 清单内部的两两冲突标记。条数上限 50，平方级比较没有性能问题。
     */
    private void markConflicts(List<AgentRegistrationVO> items) {
        for (int i = 0; i < items.size(); i++) {
            for (int j = i + 1; j < items.size(); j++) {
                AgentRegistrationVO a = items.get(i);
                AgentRegistrationVO b = items.get(j);
                if (overlaps(a, b)) {
                    a.setConflict(true);
                    b.setConflict(true);
                    a.getConflictWith().add(b.getRegistrationId());
                    b.getConflictWith().add(a.getRegistrationId());
                }
            }
        }
    }

    private boolean overlaps(AgentRegistrationVO a, AgentRegistrationVO b) {
        if (a.getStartTime() == null || a.getEndTime() == null
                || b.getStartTime() == null || b.getEndTime() == null) {
            return false;
        }
        return a.getStartTime().isBefore(b.getEndTime()) && b.getStartTime().isBefore(a.getEndTime());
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

    private int nullSafe(Integer value) {
        return value == null ? 0 : value;
    }

    // ---------- 判定口径（文档 9.7） ----------

    /** 已收到票但未入场，才谈得上取消与签到。 */
    private boolean cancellable(RegistrationStatus status, LocalDateTime startTime) {
        if (status != RegistrationStatus.REGISTERED || startTime == null) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        return startTime.isAfter(now)
                && now.isBefore(startTime.minusHours(BizConstants.CANCEL_BEFORE_START_HOURS));
    }

    /** 入场时间窗：[开场前 early-minutes, 场次结束 + late-minutes]，两端都含（文档 11.6）。 */
    private boolean checkinable(RegistrationStatus status, LocalDateTime startTime, LocalDateTime endTime) {
        if (status != RegistrationStatus.REGISTERED || startTime == null || endTime == null) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        return !now.isBefore(startTime.minusMinutes(checkinProperties.getEarlyMinutes()))
                && !now.isAfter(endTime.plusMinutes(checkinProperties.getLateMinutes()));
    }

    /** 可取消的具体拒绝理由，顺序即提示优先级。 */
    private void requireCancellable(RegistrationDetailVO detail) {
        // 付费票只能走 M7 的退票流程：金额大于 0 的报名不允许在这里直接取消
        if (detail.getAmount() != null && detail.getAmount().compareTo(BigDecimal.ZERO) > 0) {
            Long orderId = registrationMapper.selectOrderIdByRegistration(detail.getId());
            Map<String, Object> data = orderId == null
                    ? Map.of("orderPath", "/api/orders")
                    : Map.of("orderId", orderId, "refundPath", "/api/orders/" + orderId + "/refund");
            throw BizException.withData(ErrorCode.REFUND_NOT_ALLOWED, data);
        }

        LocalDateTime startTime = detail.getStartTime();
        if (startTime == null || !startTime.isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "场次已开始，无法取消报名");
        }
        if (!LocalDateTime.now().isBefore(startTime.minusHours(BizConstants.CANCEL_BEFORE_START_HOURS))) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID,
                    "开场前 " + BizConstants.CANCEL_BEFORE_START_HOURS + " 小时停止取消报名");
        }
    }

    private void applyFlags(MyRegistrationItemVO item) {
        item.setCanCancel(cancellable(item.getStatus(), item.getStartTime()));
        item.setCanCheckIn(checkinable(item.getStatus(), item.getStartTime(), item.getEndTime()));
    }

    private void applyFlags(RegistrationDetailVO detail) {
        detail.setCanCancel(cancellable(detail.getStatus(), detail.getStartTime()));
        detail.setCanCheckIn(checkinable(detail.getStatus(), detail.getStartTime(), detail.getEndTime()));
    }

    // ---------- 读取与权限 ----------

    private RegistrationDetailVO requireDetail(Long id) {
        RegistrationDetailVO detail = registrationMapper.selectDetail(id);
        if (detail == null) {
            throw new BizException(ErrorCode.REGISTRATION_NOT_FOUND);
        }
        return detail;
    }

    /** 本人 / 活动组织者 / ADMIN（文档 9.3 第 3 条）。 */
    private void requireVisible(RegistrationDetailVO detail) {
        LoginUser user = CurrentUser.require();
        if (user.isAdmin()
                || Objects.equals(user.id(), detail.getUserId())
                || Objects.equals(user.id(), detail.getOrganizerId())) {
            return;
        }
        throw new BizException(ErrorCode.FORBIDDEN);
    }

    /** 票面与二维码只对有效票开放：已取消、已退票的票码必须失效。 */
    private RegistrationDetailVO requireValidTicket(Long id) {
        RegistrationDetailVO detail = requireDetail(id);
        requireVisible(detail);
        if (detail.getStatus() != RegistrationStatus.REGISTERED
                && detail.getStatus() != RegistrationStatus.CHECKED_IN) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "该票已取消，二维码已失效");
        }
        return detail;
    }

    private RegistrationCreatedVO createdOf(Long id) {
        RegistrationDetailVO detail = requireDetail(id);
        RegistrationCreatedVO vo = new RegistrationCreatedVO();
        vo.setId(detail.getId());
        vo.setRegistrationNo(detail.getRegistrationNo());
        vo.setTicketCode(detail.getTicketCode());
        vo.setEventId(detail.getEventId());
        vo.setEventTitle(detail.getEventTitle());
        vo.setSessionId(detail.getSessionId());
        vo.setSessionTitle(detail.getSessionTitle());
        vo.setSessionStartTime(detail.getStartTime());
        vo.setTicketTypeId(detail.getTicketId());
        vo.setTicketTypeName(detail.getTicketTypeName());
        vo.setAmount(detail.getAmount());
        vo.setStatus(detail.getStatus());
        vo.setCreatedAt(detail.getCreatedAt());
        return vo;
    }

    // ---------- 校验 ----------

    private String requireIdempotencyKey(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "缺少 Idempotency-Key 请求头");
        }
        String key = raw.trim();
        if (key.length() > IDEMPOTENCY_KEY_MAX) {
            throw new BizException(ErrorCode.PARAM_INVALID, "Idempotency-Key 最长 64 个字符");
        }
        return key;
    }

    /**
     * 实名票必须填姓名与学号，且要与账号资料一致。
     * registration 表没有这两列，因此校验完即丢弃——它的作用只是拦住「借号报名」。
     */
    private void verifyRealName(TicketTypeKind type, RegistrationCreateRequest request, Long userId) {
        if (type != TicketTypeKind.REALNAME) {
            return;
        }
        String realName = trimToNull(request.getRealName());
        String studentNo = trimToNull(request.getStudentNo());
        if (realName == null || studentNo == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "实名票必须填写姓名与学号");
        }
        UserIdentityVO identity = registrationMapper.selectUserIdentity(userId);
        if (identity == null
                || !realName.equals(trimToNull(identity.getRealName()))
                || !studentNo.equalsIgnoreCase(trimToNull(identity.getStudentNo()))) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "实名信息与账号资料不一致，请先在个人资料中维护真实姓名与学号");
        }
    }

    /**
     * 报名与支付前共用的场次校验：活动已发布、场次开放、尚未开场。
     * 报名（M6）与支付成功建报名（M7）必须同口径，否则会出现「能下单不能支付」的错位。
     */
    private BookingContextVO requireOpenContext(Long sessionId) {
        BookingContextVO context = registrationMapper.selectBookingContext(sessionId);
        if (context == null) {
            throw new BizException(ErrorCode.SESSION_NOT_FOUND);
        }
        if (!EventStatus.PUBLISHED.name().equals(context.getEventStatus())) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, eventStatusMessage(context.getEventStatus()));
        }
        if (!SessionStatus.OPEN.name().equals(context.getSessionStatus())) {
            throw new BizException(ErrorCode.SESSION_CLOSED);
        }
        if (context.getStartTime() == null || !context.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.REGISTRATION_CLOSED);
        }
        return context;
    }

    private RegistrationStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return RegistrationStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "status 只能是 REGISTERED、CHECKED_IN、CANCELLED 或 REFUNDED");
        }
    }

    private String normalizeKeyword(String raw) {
        String keyword = trimToNull(raw);
        if (keyword != null && keyword.length() > KEYWORD_MAX) {
            throw new BizException(ErrorCode.PARAM_INVALID, "keyword 最长 50 个字符");
        }
        return keyword;
    }

    private String eventStatusMessage(String status) {
        if (EventStatus.DRAFT.name().equals(status)) {
            return "活动尚未发布，暂不能报名";
        }
        if (EventStatus.CANCELLED.name().equals(status)) {
            return "活动已取消";
        }
        if (EventStatus.FINISHED.name().equals(status)) {
            return "活动已结束";
        }
        return "当前活动状态不允许报名";
    }

    /**
     * 唯一键冲突分类。MySQL / Spring 把索引名带在 message 里，
     * 形如 {@code Duplicate entry '...' for key 'registration.uk_reg_idempotency'}。
     */
    private boolean hitIndex(DuplicateKeyException e, String indexName) {
        String message = e.getMessage();
        return message != null && message.contains(indexName);
    }

    private BizException mapDuplicate(DuplicateKeyException e) {
        if (hitIndex(e, "uk_reg_user_active_session")) {
            return new BizException(ErrorCode.ALREADY_REGISTERED);
        }
        return new BizException(ErrorCode.DUPLICATE_REQUEST);
    }

    // ---------- 展示与工具 ----------

    /** 票面只显示姓氏：张三 → 张*，单字姓名原样返回。 */
    private String maskName(String realName) {
        return Masker.name(realName);
    }

    /** 学号脱敏：20231234 → 2023****34。 */
    private String maskStudentNo(String studentNo) {
        if (studentNo == null || studentNo.isBlank()) {
            return studentNo;
        }
        if (studentNo.length() <= 6) {
            return "****";
        }
        return studentNo.substring(0, 4) + "****" + studentNo.substring(studentNo.length() - 2);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    /**
     * 把 ticket_code 画成 300×300 PNG，纠错级别 M（文档 9.4.5）。
     * 二维码内容只有票码本身，不拼 URL，减少扫码端解析失败面。
     */
    private byte[] renderQrCode(String content) {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, 1);
        try {
            BitMatrix matrix = new QRCodeWriter()
                    .encode(content, BarcodeFormat.QR_CODE, QRCODE_SIZE, QRCODE_SIZE, hints);
            BufferedImage image = MatrixToImageWriter.toBufferedImage(matrix);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "二维码生成失败，请稍后重试");
        }
    }

    /**
     * 并发重复提交的内部信号：抛出它让事务回滚，由 create 在事务外回查首次结果。
     * 不写堆栈——它只用于控制流，不是错误。
     */
    private static final class IdempotentReplay extends RuntimeException {

        private IdempotentReplay() {
            super("idempotency replay", null, false, false);
        }
    }
}
