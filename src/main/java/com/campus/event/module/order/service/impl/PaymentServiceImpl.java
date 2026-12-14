package com.campus.event.module.order.service.impl;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.order.convert.OrderConverter;
import com.campus.event.module.order.dto.OrderRow;
import com.campus.event.module.order.dto.PayOrderReq;
import com.campus.event.module.order.dto.PaymentCallbackReq;
import com.campus.event.module.order.dto.PaymentRow;
import com.campus.event.module.order.entity.PaymentRecord;
import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.order.enums.PaymentStatus;
import com.campus.event.module.order.mapper.OrderMapper;
import com.campus.event.module.order.mapper.PaymentMapper;
import com.campus.event.module.order.service.PaymentService;
import com.campus.event.module.order.support.OrderNo;
import com.campus.event.module.order.vo.CallbackResultVO;
import com.campus.event.module.order.vo.PayResultVO;
import com.campus.event.module.registration.dto.PaidRegistrationCmd;
import com.campus.event.module.registration.dto.RegistrationTicket;
import com.campus.event.module.registration.service.RegistrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * M7 支付实现（文档 10.4.2 / 10.4.3）。
 * <p>
 * <b>一笔支付事务的固定四步</b>（顺序不可换）：
 * <ol>
 *   <li>流水 PENDING → SUCCESS（此步把 active_order 占位，撞 uk_pay_active_order 即「一单一成功」）；</li>
 *   <li>生成报名（复用 M6，不扣库存——库存下单时已扣）；</li>
 *   <li>回填订单 PENDING → PAID + registration_id（影响 0 行 = 并发重复支付，抛异常回滚）；</li>
 *   <li>写通知（REGISTER_SUCCESS）与审计（ORDER_PAID）。</li>
 * </ol>
 * 先流水后订单：若反过来，订单先变 PAID 而流水插入失败，会出现「已支付但没有收款记录」，
 * 对账时这笔钱永远对不上。
 * <p>
 * <b>幂等不在代码里判断，在数据库里</b>：{@code uk_pay_idem} 挡重复回调，
 * {@code uk_pay_active_order} 挡「不同幂等键、同一订单的第二条成功流水」。
 * 代码要做的只是把 DuplicateKeyException 翻译成 {@code duplicated=true} 或 60004，
 * 绝不把异常抛给网关（网关会无限重试）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final String CHANNEL_MOCK = "MOCK";

    /** 模拟支付时给流水用的幂等键前缀：同一 paymentNo 天然唯一，重试会生成新流水 */
    private static final String PAY_IDEM_PREFIX = "PAY:";
    /** 报名幂等键：一订单只能签发一张票，数据库层也有 uk_reg_idempotency 兜底 */
    private static final String REG_IDEM_PREFIX = "ORDER:";

    private static final String ACTION_PAID = "ORDER_PAID";
    private static final String TARGET_ORDER = "ORDER";

    private static final int MAX_NO_ATTEMPTS = 3;

    private final OrderMapper orderMapper;
    private final PaymentMapper paymentMapper;
    private final RegistrationService registrationService;
    private final NoticeService noticeService;

    // ==================================================================
    // 模拟支付
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PayResultVO pay(Long userId, Long orderId, PayOrderReq req) {
        OrderRow row = orderMapper.selectRowById(orderId);
        if (row == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        // 支付只给本人：管理员也不能替用户付钱（代付是另一套业务，本项目不做）
        if (row.getUserId() == null || !row.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        LocalDateTime now = LocalDateTime.now();
        checkPayable(row, req.getAmount(), now);

        PaymentRecord record = insertPayRecord(row, req.getAmount(), now);
        RegistrationTicket ticket = confirm(row, record, now);

        // 重新取一次订单：payTime 与 status 由回填语句写入，内存里的 row 还是旧值
        OrderRow paid = orderMapper.selectRowById(orderId);
        return OrderConverter.toPayResult(paid, record.getPaymentNo(), ticket);
    }

    /**
     * 发起支付时插入 PENDING 流水。
     * <p>
     * 幂等键用「PAY:流水号」而不是「PAY:订单号」：同一订单允许多次发起（失败重试、用户重开页面），
     * 若按订单号做幂等键，第一次失败后用户就永远付不了了。真正防「一单两笔成功」的是
     * {@code uk_pay_active_order}，不是幂等键。
     */
    private PaymentRecord insertPayRecord(OrderRow row, BigDecimal amount, LocalDateTime now) {
        for (int attempt = 0; attempt < MAX_NO_ATTEMPTS; attempt++) {
            String paymentNo = OrderNo.paymentNo(now);
            try {
                return doInsert(row, paymentNo, PAY_IDEM_PREFIX + paymentNo, amount, CHANNEL_MOCK);
            } catch (DuplicateKeyException e) {
                if (isActiveOrderConflict(e)) {
                    // 该订单已有成功流水：并发的第二个支付请求
                    throw new BizException(ErrorCode.ORDER_ALREADY_PAID);
                }
                // 同一秒内流水号撞车（uk_pay_no）：换号重试
                log.warn("支付流水号撞唯一键，换号重试第 {} 次 paymentNo={}", attempt + 1, paymentNo);
            }
        }
        throw new BizException(ErrorCode.DB_ERROR, "支付流水创建失败，请稍后重试");
    }

    /** 支付前置校验：状态 → 时限 → 金额，三个失败码各有含义，不能合并成一个。 */
    private void checkPayable(OrderRow row, BigDecimal amount, LocalDateTime now) {
        if (OrderStatus.PAID.name().equals(row.getStatus())) {
            throw new BizException(ErrorCode.ORDER_ALREADY_PAID);
        }
        if (OrderStatus.EXPIRED.name().equals(row.getStatus())) {
            throw new BizException(ErrorCode.ORDER_EXPIRED);
        }
        if (!OrderStatus.PENDING.name().equals(row.getStatus())) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "当前状态 " + row.getStatus() + "，仅待支付订单可支付");
        }
        // 还是 PENDING 但已过截止时间：定时任务可能还没跑到，这里不能放行
        if (row.getExpireTime() != null && !now.isBefore(row.getExpireTime())) {
            throw new BizException(ErrorCode.ORDER_EXPIRED);
        }
        if (amount == null || amount.compareTo(row.getAmount()) != 0) {
            // 金额不一致是最典型的「前端改价」攻击面，必须单独一个码（60005）
            throw new BizException(ErrorCode.PAY_AMOUNT_MISMATCH);
        }
    }

    // ==================================================================
    // 支付回调
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CallbackResultVO handleCallback(PaymentCallbackReq req) {
        OrderRow row = orderMapper.selectRowByNo(req.getOrderNo());
        if (row == null) {
            // 找不到订单的回调没有落点：既不能写流水（外键约束），也无从补单，只能报 60001
            throw new BizException(ErrorCode.ORDER_NOT_FOUND, "回调的订单不存在：" + req.getOrderNo());
        }

        // ---------- 第一层幂等：同一个幂等键已经处理过 ----------
        PaymentRow existing = paymentMapper.selectByIdempotencyKey(req.getIdempotencyKey());
        if (existing != null) {
            return duplicated(existing.getOrderId(), "幂等键重复回调");
        }
        // ---------- 订单已终结（PAID/REFUNDED）：不同幂等键但同一单，同样按重复处理 ----------
        if (OrderStatus.PAID.name().equals(row.getStatus())
                || OrderStatus.REFUNDED.name().equals(row.getStatus())) {
            return duplicated(row.getId(), "订单已支付，忽略重复回调");
        }
        if (OrderStatus.EXPIRED.name().equals(row.getStatus())
                || OrderStatus.CANCELLED.name().equals(row.getStatus())) {
            // 订单已关闭却收到成功回调：真实场景需要退款给用户，本项目直接拒绝并留日志
            log.warn("已关闭订单收到支付回调 orderNo={} status={}", req.getOrderNo(), row.getStatus());
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "当前状态 " + row.getStatus() + "，无法确认支付");
        }

        // ---------- 失败回调：只留痕，不改订单 ----------
        if (!Boolean.TRUE.equals(req.getSuccess())) {
            insertFailed(row, req);
            return CallbackResultVO.of(false, row.getId());
        }

        // ---------- 金额校验：网关报文金额必须等于订单金额 ----------
        if (req.getAmount() == null || req.getAmount().compareTo(row.getAmount()) != 0) {
            throw new BizException(ErrorCode.PAY_AMOUNT_MISMATCH);
        }
        // ---------- 流水号已存在：同一笔流水换了幂等键重投，按重复处理 ----------
        if (paymentMapper.selectByPaymentNo(req.getPaymentNo()) != null) {
            return duplicated(row.getId(), "流水号重复回调");
        }

        PaymentRecord record;
        try {
            // 回调用网关给的流水号与幂等键，**不允许换号**：换号等于承认了一条伪造流水
            record = doInsert(row, req.getPaymentNo(), req.getIdempotencyKey(),
                    req.getAmount(), channelOf(req));
        } catch (DuplicateKeyException e) {
            // 并发重复投递（预查询与插入之间的窗口）：同样按重复处理，绝不能报错
            return duplicated(row.getId(), "流水/幂等键并发重复写入");
        }
        confirm(row, record, LocalDateTime.now());
        return CallbackResultVO.of(false, row.getId());
    }

    // ==================================================================
    // 共用：流水 + 报名 + 回填 + 通知审计
    // ==================================================================

    private void insertFailed(OrderRow row, PaymentCallbackReq req) {
        PaymentRecord record = new PaymentRecord();
        record.setOrderId(row.getId());
        record.setPaymentNo(req.getPaymentNo());
        record.setIdempotencyKey(req.getIdempotencyKey());
        record.setAmount(req.getAmount());
        record.setChannel(channelOf(req));
        record.setStatus(PaymentStatus.FAILED.name());
        record.setFailReason(StringUtils.hasText(req.getFailReason())
                ? req.getFailReason().trim() : "支付失败");
        try {
            paymentMapper.insertPayment(record);
        } catch (DuplicateKeyException e) {
            // 同一幂等键/流水号并发写入：属于重复投递，吞掉即可（失败记录不影响主流程）
            log.warn("失败流水重复写入，已忽略 paymentNo={}", req.getPaymentNo());
        }
    }

    /**
     * 插一条 PENDING 流水（最底层，只做一件事：写库）。
     * <p>
     * 唯一键冲突**原样抛出**，由调用方翻译语义：支付路径要换号重试，
     * 回调路径要当成「重复投递」返回成功。在这里 catch 会把两种情况揉成一个错误。
     */
    private PaymentRecord doInsert(OrderRow row, String paymentNo, String idemKey,
                                   BigDecimal amount, String channel) {
        PaymentRecord record = new PaymentRecord();
        record.setOrderId(row.getId());
        record.setPaymentNo(paymentNo);
        record.setIdempotencyKey(idemKey);
        record.setAmount(amount);
        record.setChannel(channel);
        record.setStatus(PaymentStatus.PENDING.name());
        paymentMapper.insertPayment(record);
        return record;
    }

    /**
     * 确认支付：流水 SUCCESS → 报名 → 订单 PAID → 通知与审计。
     * <p>
     * 只在事务内调用。任何一步失败都抛异常，让整笔支付回滚——
     * 「钱收了但没票」比「支付失败让用户重试」严重得多。
     *
     * @return 新签发的电子票，供调用方组装响应；不用成员变量传（Service 是单例，成员变量会被并发请求互相覆盖）
     */
    private RegistrationTicket confirm(OrderRow row, PaymentRecord record, LocalDateTime now) {
        try {
            if (paymentMapper.markSuccess(record.getId(), now) != 1) {
                throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "支付流水状态异常，请重新发起支付");
            }
        } catch (DuplicateKeyException e) {
            // uk_pay_active_order：同一订单已有另一条 SUCCESS（并发重复支付）
            throw new BizException(ErrorCode.ORDER_ALREADY_PAID);
        }

        RegistrationTicket ticket = registrationService.createForPaidOrder(new PaidRegistrationCmd(
                row.getUserId(),
                row.getEventId(),
                row.getSessionId(),
                row.getTicketTypeId(),
                row.getAmount(),
                REG_IDEM_PREFIX + row.getOrderNo()));

        if (orderMapper.markPaid(row.getId(), record.getChannel(), now, ticket.id()) != 1) {
            // 影响 0 行：另一个请求刚刚把这单改成 PAID（或用户同时取消了）。
            // 必须抛异常回滚——否则这张票会被签发给一笔并非由本次支付产生的订单
            throw new BizException(ErrorCode.ORDER_ALREADY_PAID);
        }

        noticeService.sendRegisterSuccess(row.getUserId(), row.getEventId(), row.getEventTitle());
        writePaidAudit(row, ticket, record.getPaymentNo(), now);
        return ticket;
    }

    private void writePaidAudit(OrderRow row, RegistrationTicket ticket, String paymentNo, LocalDateTime now) {
        String detail = "{\"orderNo\":\"" + safe(row.getOrderNo())
                + "\",\"paymentNo\":\"" + safe(paymentNo)
                + "\",\"amount\":\"" + OrderConverter.money(row.getAmount())
                + "\",\"registrationNo\":\"" + safe(ticket.registrationNo())
                + "\",\"paidAt\":\"" + OrderConverter.format(now) + "\"}";
        orderMapper.insertAuditLog(row.getUserId(), ACTION_PAID, TARGET_ORDER, row.getId(), detail);
    }

    // ==================================================================
    // 内部工具
    // ==================================================================

    private static CallbackResultVO duplicated(Long orderId, String reason) {
        log.info("重复支付回调，忽略 orderId={} reason={}", orderId, reason);
        return CallbackResultVO.of(true, orderId);
    }

    private static String channelOf(PaymentCallbackReq req) {
        return StringUtils.hasText(req.getChannel()) ? req.getChannel().trim().toUpperCase() : CHANNEL_MOCK;
    }

    private static boolean isActiveOrderConflict(DuplicateKeyException e) {
        String message = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        return message.contains("uk_pay_active_order");
    }

    private static String safe(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
