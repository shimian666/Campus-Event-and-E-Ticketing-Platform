package com.campus.event.module.order.service.impl;

import com.campus.event.common.exception.BizDataException;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.order.convert.OrderConverter;
import com.campus.event.module.order.dto.CreateOrderReq;
import com.campus.event.module.order.dto.ExpiredOrderRow;
import com.campus.event.module.order.dto.OrderItemRow;
import com.campus.event.module.order.dto.OrderQueryReq;
import com.campus.event.module.order.dto.OrderRow;
import com.campus.event.module.order.dto.PaymentRow;
import com.campus.event.module.order.dto.TicketSaleRow;
import com.campus.event.module.order.entity.OrderItem;
import com.campus.event.module.order.entity.TicketOrder;
import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.order.mapper.OrderMapper;
import com.campus.event.module.order.mapper.PaymentMapper;
import com.campus.event.module.order.service.OrderService;
import com.campus.event.module.order.support.OrderNo;
import com.campus.event.module.order.support.OrderRule;
import com.campus.event.module.order.vo.OrderConflictVO;
import com.campus.event.module.order.vo.OrderCreateVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderSummaryVO;
import com.campus.event.module.order.vo.PaymentVO;
import com.campus.event.module.registration.service.RegistrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * M7 订单实现（文档第 10 章）。
 * <p>
 * <b>本类只做「订单自身的状态流转 + 库存名额的占用与回补」</b>；支付确认在
 * {@code PaymentServiceImpl}。分开的原因：支付那条链路要写 payment_record、生成报名、
 * 回填订单，是「跨模块的一笔事务」；而取消/退款/关单只动本模块三张表，两者的
 * 事务边界与失败语义不同，混在一起最容易出现「调用自己方法导致 @Transactional 失效」。
 * <p>
 * <b>所有状态变更都是条件更新 + 判影响行数</b>（文档 16.7）。绝不先查后改：
 * 「查出来是 PENDING，然后发 UPDATE」在并发下会让两个请求都成功。
 * <p>
 * <b>事务</b>：写方法统一 {@code rollbackFor = Exception.class}；只读方法 readOnly。
 * 关单任务逐单处理，单笔失败只记日志不影响其他订单。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    /** 单号撞唯一键时的换号重试上限 */
    private static final int MAX_NO_ATTEMPTS = 3;

    private static final String ROLE_ADMIN = "ADMIN";

    private static final String EVENT_PUBLISHED = "PUBLISHED";
    private static final String SESSION_OPEN = "OPEN";
    private static final String TICKET_PAID = "PAID";
    private static final String TICKET_OFFLINE = "OFFLINE";

    private static final String ACTION_REFUND = "TICKET_REFUND";
    private static final String TARGET_ORDER = "ORDER";

    /** 关单扫描批量上限：一次最多处理 200 单，避免某次异常堆积后一次锁太多行 */
    @Value("${order.expire-task.batch-size:200}")
    private int expireBatchSize = 200;

    private final OrderMapper orderMapper;
    private final PaymentMapper paymentMapper;
    private final OrderRule orderRule;
    private final RegistrationService registrationService;
    private final NoticeService noticeService;

    // ==================================================================
    // 下单
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderCreateVO create(Long userId, CreateOrderReq req) {
        LocalDateTime now = LocalDateTime.now();
        TicketSaleRow sale = loadSaleInfo(req);

        checkSaleable(sale, now);

        // 前置查重：给出可读的 60002 + 已有订单信息。唯一键是第二道防线（并发下才会用到）
        OrderRow active = orderMapper.selectActiveOrder(userId, req.getSessionId());
        if (active != null) {
            throw conflict(active);
        }

        // 顺序固定：先扣库存、再占名额（文档 9.5 的死锁规避：固定顺序获取行锁）
        if (orderMapper.decreaseStock(sale.getTicketTypeId()) != 1) {
            throw new BizException(ErrorCode.TICKET_SOLD_OUT);
        }
        if (orderMapper.increaseBooked(sale.getSessionId()) != 1) {
            // 名额满与场次被并发关闭都会走到这里，提示语给出可操作的两个原因
            throw new BizException(ErrorCode.SESSION_NOT_OPEN, "该场次名额已满或已停止报名");
        }

        TicketOrder order = insertOrder(userId, sale, req, now);
        insertItem(order.getId(), sale);

        return OrderConverter.toCreate(order, sale, now);
    }

    private TicketSaleRow loadSaleInfo(CreateOrderReq req) {
        TicketSaleRow sale = orderMapper.selectSaleInfo(req.getTicketTypeId());
        if (sale == null) {
            // 票种不存在 / 已删除：用「已下架」而不是「不存在」，因为对用户来说两者没有区别，
            // 而「不存在」会让人以为自己点错了票
            throw new BizException(ErrorCode.TICKET_OFF_SALE, "票种不存在或已下架");
        }
        if (!req.getSessionId().equals(sale.getSessionId())) {
            // 附带实际场次，前端可提示「该票属于另一场」
            throw new BizException(ErrorCode.TICKET_WRONG_SESSION);
        }
        return sale;
    }

    /** 下单前的一整套校验（文档 10.4.1 校验表），顺序按「越靠前越不可挽回」排列 */
    private void checkSaleable(TicketSaleRow sale, LocalDateTime now) {
        if (!EVENT_PUBLISHED.equals(sale.getEventStatus())) {
            throw new BizException(ErrorCode.EVENT_NOT_PUBLISHED);
        }
        if (!SESSION_OPEN.equals(sale.getSessionStatus())) {
            throw new BizException(ErrorCode.SESSION_NOT_OPEN, "场次未开放报名或已关闭");
        }
        if (sale.getStartTime() != null && !now.isBefore(sale.getStartTime())) {
            throw new BizException(ErrorCode.SESSION_STARTED, "场次已开始，无法下单");
        }
        if (!TICKET_PAID.equals(sale.getTicketType())) {
            // 免费票 / 实名票走 M6 的报名接口；这里给出正确入口，而不是只说「不支持」
            throw new BizException(ErrorCode.TICKET_NOT_PAID, "该票种无需下单，请使用报名接口 /api/registrations");
        }
        if (TICKET_OFFLINE.equals(sale.getTicketStatus())) {
            throw new BizException(ErrorCode.TICKET_OFF_SALE);
        }
        if (sale.getSaleStart() != null && now.isBefore(sale.getSaleStart())) {
            throw new BizException(ErrorCode.TICKET_SALE_CLOSED, "该票种尚未开售");
        }
        if (sale.getSaleEnd() != null && now.isAfter(sale.getSaleEnd())) {
            throw new BizException(ErrorCode.TICKET_SALE_CLOSED, "该票种已停止售票");
        }
        // 注意：不判 status = SOLD_OUT。status 是给人看的结果，能不能卖只认 available_stock
        // （文档 16.3：定时任务没跑到时 status 可能还是 ON_SALE，但扣减会失败，由扣减兜底）
    }

    /**
     * 插订单，撞唯一键时按索引名分流。
     * <p>
     * {@code uk_order_user_active_session}：并发的第二个请求，按「已有进行中订单」返回 60002；
     * {@code uk_order_no}：单号撞车，换号重试（随机 4 位，概率极低但必须处理）。
     */
    private TicketOrder insertOrder(Long userId, TicketSaleRow sale, CreateOrderReq req, LocalDateTime now) {
        for (int attempt = 0; attempt < MAX_NO_ATTEMPTS; attempt++) {
            TicketOrder order = new TicketOrder();
            order.setOrderNo(OrderNo.orderNo(now));
            order.setUserId(userId);
            order.setEventId(sale.getEventId());
            order.setSessionId(req.getSessionId());
            order.setAmount(priceOf(sale));
            order.setStatus(OrderStatus.PENDING.name());
            order.setExpireTime(orderRule.expireTime(now));
            try {
                orderMapper.insertOrder(order);
                return order;
            } catch (DuplicateKeyException e) {
                if (isActiveOrderConflict(e)) {
                    OrderRow active = orderMapper.selectActiveOrder(userId, req.getSessionId());
                    // active 理论上非空；为空说明是被删除的脏数据，给一个不带 payload 的 60002
                    if (active == null) {
                        throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "你有一笔进行中的订单，请先完成或取消");
                    }
                    throw conflict(active);
                }
                log.warn("订单号撞唯一键，换号重试第 {} 次 orderNo={}", attempt + 1, order.getOrderNo());
            }
        }
        throw new BizException(ErrorCode.DB_ERROR, "订单创建失败，请稍后重试");
    }

    /** 明细快照：票名与单价落库即固定，之后票种改名改价都不影响历史订单与退款金额 */
    private void insertItem(Long orderId, TicketSaleRow sale) {
        BigDecimal price = priceOf(sale);
        OrderItem item = new OrderItem();
        item.setOrderId(orderId);
        item.setTicketId(sale.getTicketTypeId());
        item.setTicketName(sale.getTicketName());
        item.setQuantity(1);
        item.setUnitPrice(price);
        item.setSubtotal(price);
        orderMapper.insertItem(item);
    }

    private static BigDecimal priceOf(TicketSaleRow sale) {
        return sale.getPrice() == null ? BigDecimal.ZERO : sale.getPrice();
    }

    /** 重复下单：60002 + 已有订单的 id 与截止时间（前端要拿它跳「继续支付」） */
    private BizDataException conflict(OrderRow active) {
        OrderConflictVO data = OrderConverter.toConflict(active);
        String message = OrderStatus.PAID.name().equals(active.getStatus())
                ? "你已购买该场次门票，请到「我的订单」查看电子票"
                : "你有一笔待支付订单，请先完成或取消";
        return new BizDataException(ErrorCode.ORDER_STATUS_INVALID, message, data);
    }

    private static boolean isActiveOrderConflict(DuplicateKeyException e) {
        String message = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        return message.contains("uk_order_user_active_session");
    }

    // ==================================================================
    // 查询
    // ==================================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<OrderSummaryVO> myOrders(Long userId, OrderQueryReq req) {
        int page = normalizePage(req.getPage());
        int size = normalizeSize(req.getSize());
        // 状态严格解析：拼错要报 10001，不能静默当成「查全部」
        OrderStatus status = OrderStatus.fromCode(req.getStatus());
        String statusCode = status == null ? null : status.name();

        long total = orderMapper.countMy(userId, statusCode);
        if (total == 0) {
            return PageResult.empty(page, size);
        }
        int offset = (page - 1) * size;
        List<OrderRow> rows = orderMapper.selectMyPage(userId, statusCode, offset, size);
        LocalDateTime now = LocalDateTime.now();
        List<OrderSummaryVO> records = rows.stream()
                .map(row -> OrderConverter.toSummary(row, orderRule, now))
                .toList();
        return PageResult.of(records, total, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDetailVO detail(Long userId, String role, Long id) {
        OrderRow row = loadVisible(userId, role, id);
        return buildDetail(row);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentVO> payments(Long userId, String role, Long id) {
        loadVisible(userId, role, id);
        return OrderConverter.toPayments(paymentMapper.selectByOrderId(id));
    }

    private OrderDetailVO buildDetail(OrderRow row) {
        List<OrderItemRow> items = orderMapper.selectItems(row.getId());
        List<PaymentRow> payments = paymentMapper.selectByOrderId(row.getId());
        return OrderConverter.toDetail(row, orderRule, items, payments, LocalDateTime.now());
    }

    // ==================================================================
    // 取消
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderSummaryVO cancel(Long userId, String role, Long id) {
        OrderRow row = loadVisible(userId, role, id);

        if (orderMapper.updateStatus(id, OrderStatus.PENDING.name(), OrderStatus.CANCELLED.name()) != 1) {
            // 影响 0 行：状态已不是 PENDING（可能刚刚支付/已超时关单）。提示语带上当前状态（文档 16.7）
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "当前状态 " + row.getStatus() + "，仅待支付订单可取消");
        }

        restoreStockAndQuota(row);
        row.setStatus(OrderStatus.CANCELLED.name());
        return OrderConverter.toSummary(row, orderRule, LocalDateTime.now());
    }

    // ==================================================================
    // 退款
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderDetailVO refund(Long userId, String role, Long id, String reason) {
        OrderRow row = loadVisible(userId, role, id);
        checkRefundable(row);

        // 顺序固定（文档 10.4.5）：订单 → 报名 → 流水 → 库存 → 名额。
        // 任何一步失败都抛异常，整笔回滚，绝不允许「报名退了但订单还 PAID」
        if (orderMapper.updateStatus(id, OrderStatus.PAID.name(), OrderStatus.REFUNDED.name()) != 1) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "当前状态 " + row.getStatus() + "，仅已支付订单可退款");
        }
        // 报名表的写操作走 M6 的 Service（文档 2.4.3「写只走对方 Service」），
        // 条件更新在对方内部，影响 0 行 = 已签到/已退，回滚整笔退款
        if (!registrationService.markRefunded(row.getRegistrationId(), LocalDateTime.now())) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "报名状态已变更，无法退款");
        }
        // 流水改状态而不是新插一条：active_order 生成列在 SUCCESS/REFUNDED 都占 order_id
        if (paymentMapper.markRefunded(id) != 1) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "未找到可退款的支付流水");
        }

        restoreStockAndQuota(row);
        writeRefundAudit(userId, row, reason);
        noticeService.sendRefund(row.getUserId(), row.getEventId(), OrderConverter.money(row.getAmount()));

        row.setStatus(OrderStatus.REFUNDED.name());
        row.setRegistrationStatus("REFUNDED");
        return buildDetail(row);
    }

    /** 退款前置校验（文档 10.4.5 校验表），每个失败都对应一个明确的码 */
    private void checkRefundable(OrderRow row) {
        if (!OrderStatus.PAID.name().equals(row.getStatus())) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "当前状态 " + row.getStatus() + "，仅已支付订单可退款");
        }
        if (paymentMapper.countRefunded(row.getId()) > 0) {
            // 订单状态为 PAID 却已有退款流水：脏数据或人工改过库，宁可拒绝也不能退两次
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "该订单已退款，请勿重复操作");
        }
        if (!"REGISTERED".equals(row.getRegistrationStatus())) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID,
                    "已签到或已退票的报名不支持退款");
        }
        if (row.getRefundable() == null || row.getRefundable() != 1) {
            throw new BizException(ErrorCode.REFUND_NOT_ALLOWED);
        }
        if (row.getStartTime() != null && !LocalDateTime.now().isBefore(row.getStartTime())) {
            throw new BizException(ErrorCode.REFUND_NOT_ALLOWED, "场次已开场，不支持退款");
        }
    }

    private void writeRefundAudit(Long operatorId, OrderRow row, String reason) {
        String reasonText = StringUtils.hasText(reason) ? reason.trim() : "用户申请";
        String detail = "{\"orderNo\":\"" + safe(row.getOrderNo())
                + "\",\"amount\":\"" + OrderConverter.money(row.getAmount())
                + "\",\"reason\":\"" + safe(reasonText) + "\"}";
        orderMapper.insertAuditLog(operatorId, ACTION_REFUND, TARGET_ORDER, row.getId(), detail);
    }

    // ==================================================================
    // 超时关单
    // ==================================================================

    /**
     * 关单（文档 10.4.5 / 16.5）。
     * <p>
     * 逐单条件更新：{@code WHERE status='PENDING'} 保证与「用户最后 1 秒付款」不会双写——
     * 支付成功的那个请求把状态改成 PAID 后，本任务的 UPDATE 影响 0 行，直接跳过。
     * <p>
     * 关于通知：文档 16.5 要求「回补库存与名额、写通知」。附录 C 的 notice.type 原本只有四种，
     * 这里扩了一个 {@code ORDER_EXPIRED}（理由见 NoticeType 的类注释）——关单释放的是用户已经
     * 占住的票，不告知的话用户下次打开订单页只会看到一条莫名失效的记录。
     * 通知写失败由 {@link NoticeService#send} 内部吞掉，不影响关单本身（文档 12.1）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireOverdue() {
        LocalDateTime now = LocalDateTime.now();
        List<ExpiredOrderRow> expired = orderMapper.selectExpired(now, expireBatchSize);
        if (expired.isEmpty()) {
            return 0;
        }

        int closed = 0;
        for (ExpiredOrderRow row : expired) {
            int affected = orderMapper.updateStatus(row.getId(), OrderStatus.PENDING.name(),
                    OrderStatus.EXPIRED.name());
            if (affected != 1) {
                // 刚被支付或被用户取消：不是错误，跳过即可
                continue;
            }
            if (row.getTicketTypeId() != null) {
                orderMapper.increaseStock(row.getTicketTypeId());
            }
            orderMapper.decreaseBooked(row.getSessionId());
            // 放在回补之后：通知里说的是「名额已释放」，得先真的释放了
            noticeService.sendOrderExpired(row.getUserId(), row.getEventId(), row.getOrderNo());
            closed++;
            log.info("订单超时关单 orderId={} orderNo={} expireTime={}",
                    row.getId(), row.getOrderNo(), row.getExpireTime());
        }
        return closed;
    }

    // ==================================================================
    // 内部工具
    // ==================================================================

    /** 回补库存与名额：取消 / 退款 / 关单共用（文档 10.4.4 的两条 UPDATE，顺序无所谓但必须都做） */
    private void restoreStockAndQuota(OrderRow row) {
        List<OrderItemRow> items = orderMapper.selectItems(row.getId());
        if (!items.isEmpty() && items.get(0).getTicketId() != null) {
            orderMapper.increaseStock(items.get(0).getTicketId());
        }
        orderMapper.decreaseBooked(row.getSessionId());
    }

    /**
     * 取一条「当前用户能看」的订单：本人 → ADMIN。
     * <p>
     * 与 M6 不同，订单详情不开放给组织者：订单里含支付流水与用户身份，
     * 组织者看报名名单（M6 的 /registrations 接口）就够，不该看到别人付了多少钱。
     */
    private OrderRow loadVisible(Long userId, String role, Long id) {
        OrderRow row = orderMapper.selectRowById(id);
        if (row == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        if (row.getUserId() != null && row.getUserId().equals(userId)) {
            return row;
        }
        if (ROLE_ADMIN.equals(role)) {
            return row;
        }
        throw new BizException(ErrorCode.FORBIDDEN);
    }

    private static int normalizePage(Integer page) {
        return (page == null || page < 1) ? DEFAULT_PAGE : page;
    }

    private static int normalizeSize(Integer size) {
        if (size == null || size < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }

    /** JSON 里不能出现裸引号与反斜杠，否则 audit_log.detail 不是合法 JSON */
    private static String safe(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
