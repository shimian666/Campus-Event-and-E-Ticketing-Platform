package com.campus.event.module.order.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.common.constant.BizConstants;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.util.TicketCodeGenerator;
import com.campus.event.module.audit.enums.AuditAction;
import com.campus.event.module.audit.service.AuditService;
import com.campus.event.module.event.enums.EventStatus;
import com.campus.event.module.notice.enums.NoticeType;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.order.dto.OrderCreateRequest;
import com.campus.event.module.order.dto.OrderQuery;
import com.campus.event.module.order.dto.RefundRequest;
import com.campus.event.module.order.entity.OrderItem;
import com.campus.event.module.order.entity.TicketOrder;
import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.order.mapper.OrderItemMapper;
import com.campus.event.module.order.mapper.OrderMapper;
import com.campus.event.module.order.mapper.PaymentRecordMapper;
import com.campus.event.module.order.service.OrderService;
import com.campus.event.module.order.vo.OrderContextVO;
import com.campus.event.module.order.vo.OrderCreatedVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderListItemVO;
import com.campus.event.module.order.vo.PaymentVO;
import com.campus.event.module.order.vo.RefundContextVO;
import com.campus.event.module.order.vo.RefundResultVO;
import com.campus.event.module.registration.enums.RegistrationStatus;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.session.enums.SessionStatus;
import com.campus.event.module.ticket.enums.TicketTypeKind;
import com.campus.event.module.ticket.service.TicketService;
import com.campus.event.module.ticket.vo.TicketSnapshotVO;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 订单实现（文档第 10 章）。
 *
 * <p>六条关键设计落在这里：
 * <ul>
 *   <li>下单事务顺序与文档 10.4.1 一致：校验 → 扣库存 → 占名额 → 写订单 → 写明细；
 *       先扣库存再占名额，与 M6 报名同一把锁顺序，避免两条链路互相死锁（文档 17.3）；</li>
 *   <li>库存扣在下单而不是支付：支付后才扣会出现「付款成功却被告知售罄」，
 *       代价是必须有 expire_time 与超时关单任务把库存还回去；</li>
 *   <li>订单号撞唯一键时重新取号，最多 3 次；撞到 uk_order_user_active_session
 *       说明同一场次已有进行中的订单，按 60002 回带已有订单的 id 与 expireTime；</li>
 *   <li>取消 / 退款 / 关单全部用条件更新判流转，影响 0 行即状态已变，绝不先查后改；</li>
 *   <li>事务边界：下单用 {@link TransactionTemplate}，这样唯一键冲突可以在回滚之后
 *       回查已有订单再给出业务错误；取消与退款没有这类需求，直接用 @Transactional；</li>
 *   <li>canPay / canCancel / canRefund 只在本类计算，列表与详情共用同一口径。</li>
 * </ul>
 */
@Service
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    /** 订单号撞唯一键时的重试上限，与票码生成同口径（文档 9.4.2） */
    private static final int CODE_RETRY = 3;

    /** 幂等键列宽，与 ticket_order 侧无关但保持与 M6 一致的提示 */
    private static final int IDEMPOTENCY_KEY_MAX = 64;

    /** 审计目标类型 */
    private static final String AUDIT_TARGET = "ORDER";

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final TicketService ticketService;
    private final RegistrationService registrationService;
    private final NoticeService noticeService;
    private final AuditService auditService;
    private final TicketCodeGenerator codeGenerator;
    private final TransactionTemplate transactionTemplate;

    public OrderServiceImpl(OrderMapper orderMapper,
                            OrderItemMapper orderItemMapper,
                            PaymentRecordMapper paymentRecordMapper,
                            TicketService ticketService,
                            RegistrationService registrationService,
                            NoticeService noticeService,
                            AuditService auditService,
                            TicketCodeGenerator codeGenerator,
                            PlatformTransactionManager transactionManager) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.paymentRecordMapper = paymentRecordMapper;
        this.ticketService = ticketService;
        this.registrationService = registrationService;
        this.noticeService = noticeService;
        this.auditService = auditService;
        this.codeGenerator = codeGenerator;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // ---------- 下单 ----------

    @Override
    public OrderCreatedVO create(OrderCreateRequest request, String idempotencyKey) {
        LoginUser user = CurrentUser.require();
        // 幂等键只校验长度：下单的重复提交由 uk_order_user_active_session 兜底（附录 B）
        requireIdempotencyKeyIfPresent(idempotencyKey);

        OrderContextVO context = requireSellableContext(request.getSessionId());
        TicketSnapshotVO ticket = ticketService.requireBookable(request.getTicketTypeId(), request.getSessionId());
        if (ticket.type() != TicketTypeKind.PAID) {
            throw new BizException(ErrorCode.TICKET_REQUIRES_PAYMENT, "该票种无需支付，请直接提交报名");
        }
        if (registrationService.hasActiveRegistration(request.getSessionId())) {
            throw new BizException(ErrorCode.ALREADY_REGISTERED);
        }
        TicketOrder active = orderMapper.selectActiveByUserAndSession(user.id(), request.getSessionId());
        if (active != null) {
            throw pendingOrder(active);
        }

        try {
            TicketOrder saved = transactionTemplate.execute(status -> doCreate(user, context, ticket));
            if (saved == null) {
                throw new BizException(ErrorCode.INTERNAL_ERROR);
            }
            return createdOf(saved, context, ticket);
        } catch (DuplicateKeyException e) {
            if (hitIndex(e, "uk_order_user_active_session")) {
                TicketOrder exists = orderMapper.selectActiveByUserAndSession(user.id(), request.getSessionId());
                if (exists != null) {
                    throw pendingOrder(exists);
                }
            }
            throw new BizException(ErrorCode.DUPLICATE_REQUEST);
        }
    }

    /**
     * 下单事务主体：扣库存 → 占名额 → 写订单 → 写明细。
     * 任何一步失败都抛异常整笔回滚，不会留下「扣了库存但没有订单」的孤儿数据。
     */
    private TicketOrder doCreate(LoginUser user, OrderContextVO context, TicketSnapshotVO ticket) {
        ticketService.decreaseStock(ticket.id());
        if (orderMapper.bookSeat(context.getSessionId()) == 0) {
            throw new BizException(ErrorCode.SESSION_CLOSED, "该场次名额已满或已关闭，请稍后重试");
        }

        TicketOrder order = insertOrder(user.id(), context, ticket);

        BigDecimal price = priceOf(ticket);
        OrderItem item = new OrderItem();
        item.setOrderId(order.getId());
        item.setTicketId(ticket.id());
        item.setTicketName(ticket.name());
        item.setQuantity(1);
        item.setUnitPrice(price);
        item.setSubtotal(price);
        orderItemMapper.insert(item);
        return order;
    }

    /** 订单号撞唯一键时重新取号，最多 3 次；其他唯一键冲突原样抛给外层分类。 */
    private TicketOrder insertOrder(Long userId, OrderContextVO context, TicketSnapshotVO ticket) {
        BigDecimal amount = priceOf(ticket);
        DuplicateKeyException last = null;
        for (int attempt = 1; attempt <= CODE_RETRY; attempt++) {
            LocalDateTime now = LocalDateTime.now();
            TicketOrder order = new TicketOrder();
            order.setOrderNo(codeGenerator.orderNo(
                    () -> orderMapper.countByMinute(now.withSecond(0).withNano(0))));
            order.setUserId(userId);
            order.setEventId(context.getEventId());
            order.setSessionId(context.getSessionId());
            order.setAmount(amount);
            order.setStatus(OrderStatus.PENDING);
            order.setExpireTime(now.plusMinutes(BizConstants.ORDER_EXPIRE_MINUTES));

            try {
                orderMapper.insert(order);
                return order;
            } catch (DuplicateKeyException e) {
                if (!hitIndex(e, "uk_order_no")) {
                    throw e;
                }
                last = e;
            }
        }
        throw last;
    }

    // ---------- 查询 ----------

    @Override
    public PageResult<OrderListItemVO> myOrders(OrderQuery query) {
        LoginUser user = CurrentUser.require();
        OrderStatus status = parseStatus(query.getStatus());

        IPage<OrderListItemVO> page = orderMapper.selectMyPage(
                PageResult.toPage(query.getPage(), query.getSize()), user.id(), status);
        page.getRecords().forEach(this::applyFlags);
        return PageResult.of(page);
    }

    @Override
    public OrderDetailVO detail(Long id) {
        OrderDetailVO detail = requireDetail(id);
        requireVisible(detail);

        detail.setItems(orderItemMapper.selectByOrderId(id));
        detail.setPayments(paymentRecordMapper.selectByOrderId(id));
        applyFlags(detail);
        return detail;
    }

    @Override
    public List<PaymentVO> payments(Long id) {
        OrderDetailVO detail = requireDetail(id);
        requireVisible(detail);
        return paymentRecordMapper.selectByOrderId(id);
    }

    // ---------- 取消 ----------

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        LoginUser user = CurrentUser.require();
        OrderDetailVO detail = requireDetail(id);

        boolean owner = Objects.equals(user.id(), detail.getUserId());
        if (!owner && !user.isAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        // 幂等：已经取消过就直接返回，不当作错误（文档 3.5）
        if (detail.getStatus() == OrderStatus.CANCELLED) {
            return;
        }
        if (detail.getStatus() != OrderStatus.PENDING) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "当前状态 " + detail.getStatus() + "，仅待支付订单可取消");
        }

        int affected = orderMapper.markCancelled(id, owner ? user.id() : null);
        if (affected == 0) {
            OrderDetailVO latest = requireDetail(id);
            if (latest.getStatus() == OrderStatus.CANCELLED) {
                return;
            }
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "当前状态 " + latest.getStatus() + "，仅待支付订单可取消");
        }

        // 回补顺序与下单相反：先名额后库存（文档 10.4.4）
        orderMapper.releaseSeat(detail.getSessionId());
        ticketService.increaseStock(detail.getTicketTypeId());

        noticeService.notify(detail.getUserId(), detail.getEventId(), NoticeType.EVENT_CHANGED,
                "订单已取消",
                "你已取消「" + nullSafe(detail.getEventTitle()) + "」"
                        + nullSafe(detail.getSessionTitle()) + " 的订单，名额与余票已释放。");
    }

    // ---------- 退款 ----------

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundResultVO refund(Long id, RefundRequest request) {
        LoginUser user = CurrentUser.require();
        RefundContextVO context = orderMapper.selectRefundContext(id);
        if (context == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        if (!Objects.equals(user.id(), context.getUserId()) && !user.isAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        requireRefundable(context);
        if (paymentRecordMapper.countRefunded(id) > 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "该订单已退款，请勿重复申请");
        }

        // 事务内顺序固定（文档 10.4.5）：订单 → 报名 → 流水 → 库存 → 名额 → 审计 → 通知
        if (orderMapper.markRefunded(id) == 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "当前订单状态已变化，仅已支付订单可退款");
        }
        registrationService.markRefunded(context.getRegistrationId());
        if (paymentRecordMapper.markRefundedByOrder(id) == 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "未找到可退款的支付流水");
        }
        ticketService.increaseStock(context.getTicketId());
        orderMapper.releaseSeat(context.getSessionId());

        String reason = trimToNull(request == null ? null : request.getReason());
        auditService.record(AuditAction.TICKET_REFUND, AUDIT_TARGET, id,
                auditDetail(context, reason));
        noticeService.notify(context.getUserId(), context.getEventId(), NoticeType.REFUND,
                "退款完成",
                "「" + nullSafe(context.getEventTitle()) + "」的订单已退款 ¥"
                        + money(context.getAmount()) + "，已原路退回。");

        RefundResultVO vo = new RefundResultVO();
        vo.setOrderId(id);
        vo.setOrderNo(context.getOrderNo());
        vo.setStatus(OrderStatus.REFUNDED);
        vo.setRefundAmount(context.getAmount());
        vo.setRegistrationId(context.getRegistrationId());
        vo.setRegistrationStatus(RegistrationStatus.REFUNDED);
        vo.setRefundedAt(LocalDateTime.now());
        return vo;
    }

    /** 退款六个条件的判定顺序（文档 10.4.5 校验表），提示文案按最具体的那条给出。 */
    private void requireRefundable(RefundContextVO context) {
        if (context.getStatus() != OrderStatus.PAID) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "当前状态 " + context.getStatus() + "，仅已支付订单可退款");
        }
        if (context.getRegistrationId() == null || context.getRegistrationStatus() == null) {
            throw new BizException(ErrorCode.REGISTRATION_NOT_FOUND, "该订单尚未生成报名，无法退款");
        }
        if (context.getRegistrationStatus() == RegistrationStatus.CHECKED_IN) {
            throw new BizException(ErrorCode.REFUND_NOT_ALLOWED, "已签到的票不支持退票");
        }
        if (context.getRegistrationStatus() != RegistrationStatus.REGISTERED) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "该票已取消或已退，无法再次退款");
        }
        if (context.getRefundable() == null || context.getRefundable() != 1) {
            throw new BizException(ErrorCode.REFUND_NOT_ALLOWED, "该票种不支持退票");
        }
        if (context.getTicketId() == null) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "订单缺少票种明细，无法退款");
        }
        if (context.getStartTime() == null || !context.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.REFUND_NOT_ALLOWED, "场次已开始，不支持退票");
        }
    }

    // ---------- 超时关单 ----------

    @Override
    public int expireOverdue() {
        List<Long> ids = orderMapper.selectExpireIds(BizConstants.ORDER_EXPIRE_BATCH_SIZE);
        int closed = 0;
        for (Long orderId : ids) {
            try {
                Boolean done = transactionTemplate.execute(status -> expire(orderId));
                if (Boolean.TRUE.equals(done)) {
                    closed++;
                }
            } catch (Exception e) {
                // 逐单独立事务：一条脏数据不能把整批回滚掉（文档 18.2）
                log.error("关单失败 orderId={}", orderId, e);
            }
        }
        return closed;
    }

    /** 单笔关单：条件更新判流转，已被支付或取消的订单影响 0 行，直接跳过。 */
    private boolean expire(Long orderId) {
        if (orderMapper.markExpired(orderId) == 0) {
            return false;
        }
        OrderDetailVO detail = orderMapper.selectDetail(orderId, null);
        if (detail == null) {
            return false;
        }
        orderMapper.releaseSeat(detail.getSessionId());
        ticketService.increaseStock(detail.getTicketTypeId());
        noticeService.notify(detail.getUserId(), detail.getEventId(), NoticeType.EVENT_CHANGED,
                "订单已超时关闭",
                "订单「" + nullSafe(detail.getOrderNo()) + "」超过 "
                        + BizConstants.ORDER_EXPIRE_MINUTES + " 分钟未支付，已自动关闭，名额与余票已释放。");
        return true;
    }

    // ---------- 判定口径 ----------

    private void applyFlags(OrderListItemVO item) {
        item.setCanPay(canPay(item.getStatus(), item.getExpireTime()));
        item.setCanCancel(item.getStatus() == OrderStatus.PENDING);
        item.setCanRefund(canRefund(item.getStatus(), item.getRegistrationStatus(),
                item.getRefundable(), item.getStartTime()));
    }

    private void applyFlags(OrderDetailVO detail) {
        detail.setCanPay(canPay(detail.getStatus(), detail.getExpireTime()));
        detail.setCanCancel(detail.getStatus() == OrderStatus.PENDING);
        detail.setCanRefund(canRefund(detail.getStatus(), detail.getRegistrationStatus(),
                detail.getRefundable(), detail.getStartTime()));
    }

    private boolean canPay(OrderStatus status, LocalDateTime expireTime) {
        return status == OrderStatus.PENDING
                && expireTime != null
                && expireTime.isAfter(LocalDateTime.now());
    }

    private boolean canRefund(OrderStatus status, RegistrationStatus registrationStatus,
                              Integer refundable, LocalDateTime startTime) {
        return status == OrderStatus.PAID
                && registrationStatus == RegistrationStatus.REGISTERED
                && refundable != null && refundable == 1
                && startTime != null && startTime.isAfter(LocalDateTime.now());
    }

    // ---------- 校验与读取 ----------

    /**
     * 下单前的场次校验（文档 10.4.1 校验表第一行）。
     * 与 M6 报名同口径：活动已发布、场次开放、尚未开场。
     */
    private OrderContextVO requireSellableContext(Long sessionId) {
        OrderContextVO context = orderMapper.selectOrderContext(sessionId);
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

    private OrderDetailVO requireDetail(Long id) {
        OrderDetailVO detail = orderMapper.selectDetail(id, null);
        if (detail == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        return detail;
    }

    /** 本人 / ADMIN（文档 10.3 第 3、8 条）。 */
    private void requireVisible(OrderDetailVO detail) {
        LoginUser user = CurrentUser.require();
        if (user.isAdmin() || Objects.equals(user.id(), detail.getUserId())) {
            return;
        }
        throw new BizException(ErrorCode.FORBIDDEN);
    }

    private BizException pendingOrder(TicketOrder active) {
        // 用 LinkedHashMap 而不是 Map.of：expireTime 理论上非空，但 Map.of 不接受 null，
        // 真出现脏数据时会把一个业务提示变成 NPE。
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("orderId", active.getId());
        data.put("expireTime", active.getExpireTime());
        return BizException.withData(ErrorCode.ORDER_STATUS_INVALID,
                "你有一笔待支付订单，请先完成或取消", data);
    }

    private OrderCreatedVO createdOf(TicketOrder order, OrderContextVO context, TicketSnapshotVO ticket) {
        OrderCreatedVO vo = new OrderCreatedVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setEventId(context.getEventId());
        vo.setEventTitle(context.getEventTitle());
        vo.setSessionId(context.getSessionId());
        vo.setTicketTypeId(ticket.id());
        vo.setTicketTypeName(ticket.name());
        vo.setAmount(order.getAmount());
        vo.setStatus(order.getStatus());
        vo.setExpireTime(order.getExpireTime());
        vo.setServerTime(LocalDateTime.now());
        return vo;
    }

    // ---------- 工具 ----------

    private void requireIdempotencyKeyIfPresent(String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        if (raw.trim().length() > IDEMPOTENCY_KEY_MAX) {
            throw new BizException(ErrorCode.PARAM_INVALID, "Idempotency-Key 最长 64 个字符");
        }
    }

    private OrderStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return OrderStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "status 只能是 PENDING、PAID、CANCELLED、REFUNDED 或 EXPIRED");
        }
    }

    private String eventStatusMessage(String status) {
        if (EventStatus.DRAFT.name().equals(status)) {
            return "活动尚未发布，暂不能下单";
        }
        if (EventStatus.CANCELLED.name().equals(status)) {
            return "活动已取消";
        }
        if (EventStatus.FINISHED.name().equals(status)) {
            return "活动已结束";
        }
        return "当前活动状态不允许下单";
    }

    private BigDecimal priceOf(TicketSnapshotVO ticket) {
        return ticket.price() == null ? BigDecimal.ZERO : ticket.price();
    }

    private String money(BigDecimal amount) {
        return amount == null ? "0.00" : amount.toPlainString();
    }

    private String auditDetail(RefundContextVO context, String reason) {
        return "{\"orderNo\":\"" + nullSafe(context.getOrderNo())
                + "\",\"amount\":\"" + money(context.getAmount())
                + "\",\"reason\":\"" + nullSafe(reason).replace("\"", "'") + "\"}";
    }

    private boolean hitIndex(DuplicateKeyException e, String indexName) {
        String message = e.getMessage();
        return message != null && message.contains(indexName);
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
}
