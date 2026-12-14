package com.campus.event.module.order.service.impl;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.util.TicketCodeGenerator;
import com.campus.event.module.audit.enums.AuditAction;
import com.campus.event.module.audit.service.AuditService;
import com.campus.event.module.order.dto.PayRequest;
import com.campus.event.module.order.dto.PaymentCallbackRequest;
import com.campus.event.module.order.entity.PaymentRecord;
import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.order.enums.PaymentStatus;
import com.campus.event.module.order.mapper.OrderMapper;
import com.campus.event.module.order.mapper.PaymentRecordMapper;
import com.campus.event.module.order.service.PaymentService;
import com.campus.event.module.order.vo.CallbackResultVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.PaidRegistrationVO;
import com.campus.event.module.order.vo.PayResultVO;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.vo.RegistrationCreatedVO;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 支付实现（文档 10.4.2、10.4.3）。
 *
 * <p>四个关键点：
 * <ul>
 *   <li>事务边界用 {@link TransactionTemplate}：唯一键冲突（同一回调重复投递）要在
 *       回滚之后还能转成 duplicated=true 的正常响应，@Transactional 做不到这一点；</li>
 *   <li>金额必须比对：少了这一步，改一个请求体就能用 0.01 元买到 68 元的票（60005）；</li>
 *   <li>订单回填用条件更新（WHERE status='PENDING'），影响 0 行说明并发下已被支付或关单，
 *       整笔回滚，不会出现两条成功流水或两张票；</li>
 *   <li>通知由 M6 在生成报名时写（REGISTER_SUCCESS），本服务只写审计，避免一条成功两条通知。</li>
 * </ul>
 */
@Service
public class PaymentServiceImpl implements PaymentService {

    /** 审计目标类型 */
    private static final String AUDIT_TARGET = "ORDER";

    /** 默认支付渠道，本项目不接真实网关 */
    private static final String DEFAULT_CHANNEL = "MOCK";

    /** 渠道列宽，与 payment_record.channel VARCHAR(24) 一致 */
    private static final int CHANNEL_MAX = 24;

    private final OrderMapper orderMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final RegistrationService registrationService;
    private final AuditService auditService;
    private final TicketCodeGenerator codeGenerator;
    private final TransactionTemplate transactionTemplate;

    public PaymentServiceImpl(OrderMapper orderMapper,
                              PaymentRecordMapper paymentRecordMapper,
                              RegistrationService registrationService,
                              AuditService auditService,
                              TicketCodeGenerator codeGenerator,
                              PlatformTransactionManager transactionManager) {
        this.orderMapper = orderMapper;
        this.paymentRecordMapper = paymentRecordMapper;
        this.registrationService = registrationService;
        this.auditService = auditService;
        this.codeGenerator = codeGenerator;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // ---------- 模拟支付 ----------

    @Override
    public PayResultVO pay(Long orderId, PayRequest request) {
        try {
            PayResultVO result = transactionTemplate.execute(status -> doPay(orderId, request));
            if (result == null) {
                throw new BizException(ErrorCode.INTERNAL_ERROR);
            }
            return result;
        } catch (DuplicateKeyException e) {
            // 并发重复支付：uk_pay_active_order 是最后一道闸，撞上就按「已支付」返回
            if (hitIndex(e, "uk_pay_active_order")) {
                throw new BizException(ErrorCode.ORDER_ALREADY_PAID);
            }
            if (hitIndex(e, "uk_pay_no")) {
                throw new BizException(ErrorCode.DUPLICATE_REQUEST);
            }
            throw e;
        }
    }

    private PayResultVO doPay(Long orderId, PayRequest request) {
        LoginUser user = CurrentUser.require();
        OrderDetailVO detail = requireOrder(orderId);
        if (!Objects.equals(user.id(), detail.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        requirePayable(detail);
        if (request.getAmount() == null || request.getAmount().compareTo(detail.getAmount()) != 0) {
            throw new BizException(ErrorCode.PAY_AMOUNT_MISMATCH);
        }
        if (detail.getTicketTypeId() == null) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "订单缺少票种明细，无法支付");
        }

        String channel = normalizeChannel(request.getChannel());
        PaymentRecord payment = insertPayment(orderId, null, null,
                detail.getAmount(), channel, PaymentStatus.SUCCESS, null);

        // 报名由 M6 生成，库存与名额已在下单时扣过，这里不再扣
        RegistrationCreatedVO registration = registrationService.createForPaidOrder(
                detail.getUserId(), detail.getSessionId(), detail.getTicketTypeId(),
                detail.getAmount(), "PAY-" + payment.getPaymentNo());

        if (orderMapper.markPaid(orderId, registration.getId(), channel) == 0) {
            // 校验到写入之间被并发改状态（另一次支付或关单），整笔回滚
            OrderDetailVO latest = requireOrder(orderId);
            throw new BizException(ErrorCode.ORDER_ALREADY_PAID,
                    "订单状态已变为 " + latest.getStatus() + "，本次支付已回滚");
        }

        auditService.record(AuditAction.ORDER_PAID, AUDIT_TARGET, orderId,
                auditDetail(detail.getOrderNo(), detail.getAmount(), payment.getPaymentNo()));

        return payResult(detail, payment.getPaymentNo(), registration);
    }

    // ---------- 支付回调 ----------

    @Override
    public CallbackResultVO callback(PaymentCallbackRequest request) {
        try {
            CallbackResultVO result = transactionTemplate.execute(status -> doCallback(request));
            if (result == null) {
                throw new BizException(ErrorCode.INTERNAL_ERROR);
            }
            return result;
        } catch (DuplicateKeyException e) {
            if (hitIndex(e, "uk_pay_idem") || hitIndex(e, "uk_pay_active_order")) {
                OrderDetailVO detail = orderMapper.selectDetail(null, request.getOrderNo());
                return CallbackResultVO.duplicated(
                        detail == null ? null : detail.getId(),
                        detail == null ? null : detail.getStatus().name());
            }
            throw e;
        }
    }

    private CallbackResultVO doCallback(PaymentCallbackRequest request) {
        OrderDetailVO detail = orderMapper.selectDetail(null, request.getOrderNo());
        if (detail == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }

        // 第 1 层幂等：同一回调被原样重投，幂等键已经落库
        PaymentRecord delivered = paymentRecordMapper.selectByIdempotencyKey(request.getIdempotencyKey());
        if (delivered != null) {
            return CallbackResultVO.duplicated(detail.getId(), detail.getStatus().name());
        }

        if (request.getAmount() == null || request.getAmount().compareTo(detail.getAmount()) != 0) {
            throw new BizException(ErrorCode.PAY_AMOUNT_MISMATCH);
        }
        String channel = normalizeChannel(request.getChannel());

        // 第 2 层幂等：不同幂等键但订单已经支付过（前端重复点击、网关重复通知）。
        // 放在成功/失败分支之前：已支付订单再收到「失败」回调也不能写一条 FAILED 流水。
        if (detail.getStatus() == OrderStatus.PAID || detail.getStatus() == OrderStatus.REFUNDED) {
            return CallbackResultVO.duplicated(detail.getId(), detail.getStatus().name());
        }

        if (!Boolean.TRUE.equals(request.getSuccess())) {
            insertPayment(detail.getId(), request.getPaymentNo(), request.getIdempotencyKey(),
                    request.getAmount(), channel, PaymentStatus.FAILED, "回调声明支付失败");
            return CallbackResultVO.accepted(detail.getId(), detail.getStatus().name());
        }

        if (detail.getStatus() == OrderStatus.EXPIRED) {
            throw new BizException(ErrorCode.ORDER_EXPIRED,
                    "订单状态为 " + detail.getStatus() + "，回调未生效");
        }
        if (detail.getStatus() != OrderStatus.PENDING) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "订单状态为 " + detail.getStatus() + "，回调未生效");
        }
        if (paymentRecordMapper.selectActiveByOrder(detail.getId()) != null) {
            return CallbackResultVO.duplicated(detail.getId(), detail.getStatus().name());
        }
        if (detail.getTicketTypeId() == null) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "订单缺少票种明细，无法生成报名");
        }

        insertPayment(detail.getId(), request.getPaymentNo(), request.getIdempotencyKey(),
                request.getAmount(), channel, PaymentStatus.SUCCESS, null);

        RegistrationCreatedVO registration = registrationService.createForPaidOrder(
                detail.getUserId(), detail.getSessionId(), detail.getTicketTypeId(),
                detail.getAmount(), request.getIdempotencyKey());

        if (orderMapper.markPaid(detail.getId(), registration.getId(), channel) == 0) {
            OrderDetailVO latest = requireOrder(detail.getId());
            return CallbackResultVO.duplicated(latest.getId(), latest.getStatus().name());
        }

        // 回调没有登录上下文，操作人取订单持有人（文档 10.4.2 第 6 步）
        auditService.recordBy(detail.getUserId(), AuditAction.ORDER_PAID, AUDIT_TARGET, detail.getId(),
                auditDetail(detail.getOrderNo(), detail.getAmount(), request.getPaymentNo()));

        return CallbackResultVO.accepted(detail.getId(), OrderStatus.PAID.name());
    }

    // ---------- 校验与工具 ----------

    /** 支付前的状态校验（文档 10.4.2 第 1 步）：过期 60003、已支付 60004、其余非法流转 60002。 */
    private void requirePayable(OrderDetailVO detail) {
        OrderStatus status = detail.getStatus();
        if (status == OrderStatus.PAID) {
            throw new BizException(ErrorCode.ORDER_ALREADY_PAID);
        }
        if (status == OrderStatus.REFUNDED) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "订单已退款，无法再次支付");
        }
        if (status == OrderStatus.EXPIRED) {
            throw new BizException(ErrorCode.ORDER_EXPIRED);
        }
        if (status != OrderStatus.PENDING) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "当前状态 " + status + "，仅待支付订单可支付");
        }
        if (detail.getExpireTime() == null || !detail.getExpireTime().isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.ORDER_EXPIRED);
        }
    }

    private OrderDetailVO requireOrder(Long orderId) {
        OrderDetailVO detail = orderMapper.selectDetail(orderId, null);
        if (detail == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        return detail;
    }

    /**
     * 写一条支付流水。paymentNo 为空时按「P + 秒 + 3 位序号」生成；
     * 直接支付时幂等键用 PAY-{paymentNo}，回调时用网关给的值。
     */
    private PaymentRecord insertPayment(Long orderId, String paymentNo, String idempotencyKey,
                                        BigDecimal amount, String channel,
                                        PaymentStatus status, String failReason) {
        LocalDateTime now = LocalDateTime.now();
        PaymentRecord record = new PaymentRecord();
        record.setOrderId(orderId);
        String no = paymentNo == null
                ? codeGenerator.paymentNo(() -> paymentRecordMapper.countBySecond(now.withNano(0)))
                : paymentNo;
        record.setPaymentNo(no);
        record.setIdempotencyKey(idempotencyKey == null ? "PAY-" + no : idempotencyKey);
        record.setAmount(amount);
        record.setChannel(channel);
        record.setStatus(status);
        record.setFailReason(failReason);
        record.setPaidAt(status == PaymentStatus.SUCCESS ? LocalDateTime.now() : null);
        paymentRecordMapper.insert(record);
        return record;
    }

    private PayResultVO payResult(OrderDetailVO detail, String paymentNo, RegistrationCreatedVO registration) {
        PayResultVO vo = new PayResultVO();
        vo.setOrderId(detail.getId());
        vo.setOrderNo(detail.getOrderNo());
        vo.setStatus(OrderStatus.PAID);
        vo.setPayTime(LocalDateTime.now());
        vo.setPaymentNo(paymentNo);

        if (registration != null) {
            PaidRegistrationVO reg = new PaidRegistrationVO();
            reg.setId(registration.getId());
            reg.setRegistrationNo(registration.getRegistrationNo());
            reg.setTicketCode(registration.getTicketCode());
            reg.setStatus(registration.getStatus() == null ? null : registration.getStatus().name());
            vo.setRegistration(reg);
        }
        return vo;
    }

    private String normalizeChannel(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_CHANNEL;
        }
        String channel = raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (channel.length() > CHANNEL_MAX) {
            throw new BizException(ErrorCode.PARAM_INVALID, "支付渠道最长 24 个字符");
        }
        return channel;
    }

    private String auditDetail(String orderNo, BigDecimal amount, String paymentNo) {
        return "{\"orderNo\":\"" + nullSafe(orderNo)
                + "\",\"amount\":\"" + (amount == null ? "0.00" : amount.toPlainString())
                + "\",\"paymentNo\":\"" + nullSafe(paymentNo) + "\"}";
    }

    private boolean hitIndex(DuplicateKeyException e, String indexName) {
        String message = e.getMessage();
        return message != null && message.contains(indexName);
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
