package com.campus.event.module.registration.service.impl;

import com.campus.event.common.exception.BizDataException;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.registration.convert.RegistrationConverter;
import com.campus.event.module.registration.dto.CreateRegistrationReq;
import com.campus.event.module.registration.dto.EventRegistrationQueryReq;
import com.campus.event.module.registration.dto.EventRegistrationRow;
import com.campus.event.module.registration.dto.PaidRegistrationCmd;
import com.campus.event.module.registration.dto.RegistrationQueryReq;
import com.campus.event.module.registration.dto.RegistrationRow;
import com.campus.event.module.registration.dto.RegistrationSaleRow;
import com.campus.event.module.registration.dto.RegistrationTicket;
import com.campus.event.module.registration.dto.TicketHolderRow;
import com.campus.event.module.registration.entity.Registration;
import com.campus.event.module.registration.enums.RegistrationStatus;
import com.campus.event.module.registration.mapper.RegistrationMapper;
import com.campus.event.module.registration.rule.RegistrationRule;
import com.campus.event.module.registration.service.RegistrationService;
import com.campus.event.module.registration.support.RegistrationCodes;
import com.campus.event.module.registration.support.TicketQrCode;
import com.campus.event.module.registration.vo.CancelRegistrationVO;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import com.campus.event.module.registration.vo.RegistrationCreateVO;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.module.registration.vo.RegistrationItemVO;
import com.campus.event.module.registration.vo.TicketCheckinRecordVO;
import com.campus.event.module.registration.vo.TicketVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * M6 报名与电子票实现。
 * <p>
 * 读路径全部 {@code @Transactional(readOnly = true)}，明确「这些方法不写库」。
 * <p>
 * 写路径分两类，事务归属不同，这一点比代码本身更重要：
 * <ul>
 *   <li>{@link #create} / {@link #cancel}：<b>自己开事务</b>——它们是完整的业务动作，
 *       扣库存、占名额、写报名必须一起成功或一起失败；</li>
 *   <li>{@link #markCheckedIn}（M8）/ {@link #createForPaidOrder}（M7）/ {@link #markRefunded}（M7）：
 *       <b>不开事务</b>，跟随调用方。写成 REQUIRES_NEW 会让「多表一起改」的上下游半途提交。</li>
 * </ul>
 * 归属校验的三级顺序（文档 3.4）：本人 → 该活动组织者 → ADMIN，其余一律 20003。
 * 注意「不存在」用 50002、「存在但无权」用 20003，不合并：前者是前端传错 id，
 * 后者是越权尝试，混在一起会让前端没法给出正确提示。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrationServiceImpl implements RegistrationService {

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    /** 单号/票码撞唯一键时的换号重试上限（文档 9.4.6：最多 3 次） */
    private static final int MAX_CODE_ATTEMPTS = 3;

    /** Idempotency-Key 的列宽上限（schema: idempotency_key VARCHAR(64)） */
    private static final int MAX_IDEMPOTENCY_KEY = 64;

    private static final String SCOPE_UPCOMING = "upcoming";
    private static final String SCOPE_PAST = "past";
    private static final String SCOPE_ALL = "all";
    private static final Set<String> SCOPES = Set.of(SCOPE_UPCOMING, SCOPE_PAST, SCOPE_ALL);

    private static final String ROLE_ADMIN = "ADMIN";
    private static final String ROLE_ORGANIZER = "ORGANIZER";

    private static final String EVENT_PUBLISHED = "PUBLISHED";
    private static final String SESSION_OPEN = "OPEN";
    private static final String TICKET_PAID = "PAID";
    private static final String TICKET_REALNAME = "REALNAME";
    private static final String TICKET_OFFLINE = "OFFLINE";

    private final RegistrationMapper registrationMapper;
    private final RegistrationRule registrationRule;
    private final NoticeService noticeService;

    // ==================================================================
    // 提交报名（文档 9.5 的完整事务）
    // ==================================================================

    /**
     * 事务内顺序不可调换（文档 9.5 / 17.3）：
     * 幂等预检 → 取数校验 → 扣库存 → 占名额 → 写报名 → 发通知。
     * <p>
     * <b>先扣库存再插报名</b>不是随意的：M7 下单是同一个顺序，两条链路按相同顺序获取行锁，
     * 才不会出现「报名持有 ticket_type 锁等 event_session、下单持有 event_session 锁等 ticket_type」
     * 的互相等待。
     * <p>
     * <b>通知放在最后一步且失败不回滚</b>：{@code NoticeService.send()} 内部 catch 掉异常只记 warn，
     * 因此「通知挂了但票发出去了」是允许的；反过来「票没发出去但通知说报名成功」才是事故。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RegistrationCreateVO create(Long userId, CreateRegistrationReq req, String idempotencyKey) {
        String idemKey = normalizeIdempotencyKey(idempotencyKey);
        LocalDateTime now = LocalDateTime.now();

        // ① 幂等预检：命中就直接返回首次结果，绝不再扣一次库存
        if (idemKey != null) {
            Registration exist = registrationMapper.selectByIdempotencyKey(idemKey);
            if (exist != null) {
                if (!userId.equals(exist.getUserId())) {
                    // 前端把别人的幂等键发过来了：不能把别人的票当成本次结果返回
                    throw new BizException(ErrorCode.FORBIDDEN);
                }
                log.info("幂等命中，返回首次报名结果 userId={} registrationId={}", userId, exist.getId());
                return RegistrationConverter.toCreate(loadDetail(exist.getId()));
            }
        }

        // ② 一次性取数 + 校验
        RegistrationSaleRow sale = registrationMapper.selectSaleRow(req.getSessionId(), req.getTicketTypeId());
        if (sale == null) {
            throw new BizException(ErrorCode.SESSION_NOT_FOUND);
        }
        if (sale.getTicketId() == null) {
            throw new BizException(ErrorCode.TICKET_NOT_FOUND);
        }
        checkRegisterable(sale, req.getSessionId(), now);
        checkRealName(sale, req, userId);

        // ③ 前置查重：给可读的 50001。并发下两个请求会同时查到 null，
        //    真正的防线是后面的 uk_reg_user_active_session
        if (registrationMapper.selectActiveRegistrationId(userId, req.getSessionId()) != null) {
            throw new BizException(ErrorCode.ALREADY_REGISTERED);
        }

        // ④ 原子扣库存：影响 0 行 = 已售罄
        if (registrationMapper.decreaseStock(sale.getTicketId()) != 1) {
            throw new BizException(ErrorCode.TICKET_SOLD_OUT);
        }
        // ⑤ 原子占名额：名额满与场次被并发关闭都会走到这里，提示语给出两个可能原因
        if (registrationMapper.increaseBooked(sale.getSessionId()) != 1) {
            throw new BizException(ErrorCode.SESSION_NOT_OPEN, "该场次名额已满或已停止报名");
        }

        // ⑥ 生成单号/票码并落库（撞号换号重试，最多 3 次）
        Registration registration = insertRegistration(userId, sale, idemKey, now);

        // ⑦ 站内通知（M9 是末端模块，只收已算好的参数；失败只丢通知）
        noticeService.sendRegisterSuccess(userId, sale.getEventId(), sale.getEventTitle());

        // ⑧ 回查详情：created_at 由数据库 DEFAULT 生成，Java 侧拿不到，必须读回来
        return RegistrationConverter.toCreate(loadDetail(registration.getId()));
    }

    /**
     * 报名资格校验（文档 9.5 第 5—6 步 + 9.4.1 的失败示例）。
     * <p>
     * 顺序按「越靠前越不可挽回」排列：活动没发布 → 场次关了 → 已开场 → 票种挂错场次 →
     * 票种下架 → 不在售卖窗口 → 付费票走错接口。把 40007 放最后是刻意的：
     * 一张票既挂错场次又是付费票时，先告诉用户「票不对」比「去下单」更有用。
     */
    private void checkRegisterable(RegistrationSaleRow sale, Long sessionId, LocalDateTime now) {
        if (!EVENT_PUBLISHED.equals(sale.getEventStatus())) {
            throw new BizException(ErrorCode.EVENT_NOT_PUBLISHED);
        }
        if (!SESSION_OPEN.equals(sale.getSessionStatus())) {
            throw new BizException(ErrorCode.SESSION_NOT_OPEN, "场次未开放报名或已关闭");
        }
        if (sale.getStartTime() != null && !now.isBefore(sale.getStartTime())) {
            throw new BizException(ErrorCode.SESSION_STARTED, "场次已开始，无法报名");
        }
        if (!sessionId.equals(sale.getTicketSessionId())) {
            throw new BizException(ErrorCode.TICKET_WRONG_SESSION);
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
        if (TICKET_PAID.equals(sale.getTicketType())) {
            // 免费票与付费票分离是刻意的（文档 10.1）：给出正确入口，而不是只说「不支持」
            throw new BizDataException(ErrorCode.TICKET_NOT_PAID,
                    "该票种需通过订单支付后获得电子票", Map.of("orderPath", "/api/orders"));
        }
    }

    /**
     * 实名票校验：姓名与学号取自账号档案，请求体传了就比对（防代报）。
     * <p>
     * 为什么不把 realName/studentNo 写进 registration：schema 是真源，那张表只有 user_id。
     * 硬加两列会让「同一张票的姓名」出现两个副本，改一次名就要同步两处。
     */
    private void checkRealName(RegistrationSaleRow sale, CreateRegistrationReq req, Long userId) {
        if (!TICKET_REALNAME.equals(sale.getTicketType())) {
            return;
        }
        TicketHolderRow holder = registrationMapper.selectHolder(userId);
        if (holder == null
                || !StringUtils.hasText(holder.getRealName())
                || !StringUtils.hasText(holder.getStudentNo())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "实名票需要先在个人资料中完善姓名与学号");
        }
        if (StringUtils.hasText(req.getRealName())
                && !req.getRealName().trim().equals(holder.getRealName())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "姓名与账号档案不一致，实名票不支持代报");
        }
        if (StringUtils.hasText(req.getStudentNo())
                && !req.getStudentNo().trim().equals(holder.getStudentNo())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "学号与账号档案不一致，实名票不支持代报");
        }
    }

    /**
     * 生成单号/票码并插入，撞唯一键时按索引名分流（文档 9.5 第 9 步）。
     * <ul>
     *   <li>{@code uk_reg_user_active_session}：并发重复报名 → 50001，不重试（重试只会一直撞同一张键）；</li>
     *   <li>{@code uk_reg_idempotency}：同一个键并发提交 → 也按已报名处理，不再扣库存；</li>
     *   <li>{@code uk_reg_no} / {@code uk_reg_ticket_code}：换号重试。</li>
     * </ul>
     */
    private Registration insertRegistration(Long userId, RegistrationSaleRow sale, String idemKey, LocalDateTime now) {
        long todayCount = registrationMapper.countByDayPrefix(RegistrationCodes.dayPrefix(now));

        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            Registration registration = new Registration();
            registration.setRegistrationNo(RegistrationCodes.registrationNo(now, todayCount, attempt));
            registration.setTicketCode(RegistrationCodes.ticketCode());
            registration.setUserId(userId);
            registration.setEventId(sale.getEventId());
            registration.setSessionId(sale.getSessionId());
            registration.setTicketId(sale.getTicketId());
            registration.setQuantity(1);
            // 免费票 0.00，实名票按票种价（可能非 0）；金额落库即快照，之后改价不影响历史票
            registration.setAmount(sale.getPrice() == null ? java.math.BigDecimal.ZERO : sale.getPrice());
            registration.setStatus(RegistrationStatus.REGISTERED.name());
            registration.setIdempotencyKey(idemKey);
            registration.setVersion(0);

            try {
                registrationMapper.insert(registration);
                return registration;
            } catch (DuplicateKeyException e) {
                if (isDuplicateRegistration(e)) {
                    log.warn("报名撞有效报名/幂等唯一键，按已报名处理 userId={} sessionId={}",
                            userId, sale.getSessionId());
                    throw new BizException(ErrorCode.ALREADY_REGISTERED);
                }
                log.warn("单号/票码撞唯一键，换号重试第 {} 次 registrationNo={}",
                        attempt + 1, registration.getRegistrationNo());
            }
        }
        // 三次都没抢到号：不是业务问题，是号段资源异常，按系统错误报（90002）
        throw new BizException(ErrorCode.DB_ERROR, "电子票生成失败，请稍后重试");
    }

    // ==================================================================
    // 取消报名（文档 9.6）
    // ==================================================================

    /**
     * 取消 = 一次状态变更 + 两次回补，同一事务。
     * <p>
     * <b>付费票在这里一律拒绝</b>（50004 + orderId）：取消只回补库存与名额，退不了钱；
     * 付费票必须走 M7 退款，那条链路还要改订单状态与支付流水。让用户在报名页点「取消」
     * 就能把钱退掉，等于绕开了订单的全部审计。
     * <p>
     * 回补顺序与报名相反：先回名额、再回库存（文档 9.6）。影响 0 行不当成失败——
     * 取消本身已经成功，回补失败说明库里的计数与报名数对不上（人工改库或历史脏数据），
     * 这时如实把 releasedStock/releasedSeat 置 false 并记 warn，比假装正常更有用。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public CancelRegistrationVO cancel(Long userId, String role, Long id) {
        RegistrationRow row = loadVisible(userId, role, id);
        LocalDateTime now = LocalDateTime.now();

        if (TICKET_PAID.equals(row.getTicketType())) {
            Long orderId = registrationMapper.selectOrderIdByRegistration(id);
            throw new BizDataException(ErrorCode.REFUND_NOT_ALLOWED,
                    "付费票请通过订单申请退款",
                    orderId == null ? null : Map.of("orderId", orderId));
        }

        checkCancelable(row, now);

        // 本人取消必须带 user_id（越权尝试影响 0 行）；ADMIN 代取消传 null 不拼该条件
        boolean delegated = ROLE_ADMIN.equals(role) && !userId.equals(row.getUserId());
        int affected = registrationMapper.markCancelled(id, delegated ? null : userId, now);
        if (affected != 1) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID,
                    "当前状态 " + row.getStatus() + "，无法取消");
        }

        boolean releasedSeat = registrationMapper.decreaseBooked(row.getSessionId()) == 1;
        boolean releasedStock = registrationMapper.increaseStock(row.getTicketId()) == 1;
        if (!releasedSeat || !releasedStock) {
            log.warn("取消报名回补异常 registrationId={} sessionId={} ticketId={} releasedSeat={} releasedStock={}",
                    id, row.getSessionId(), row.getTicketId(), releasedSeat, releasedStock);
        }

        // 不发通知：notice.type 白名单只有 4 种（REGISTER_SUCCESS / EVENT_CHANGED /
        // EVENT_REMINDER / REFUND），没有「取消报名」。与 M7 关单的处理保持一致——
        // 不擅自扩枚举破坏前端映射表，用户回到票夹看到 CANCELLED 即可
        CancelRegistrationVO vo = new CancelRegistrationVO();
        vo.setId(id);
        vo.setStatus(RegistrationStatus.CANCELLED.name());
        vo.setReleasedStock(releasedStock);
        vo.setReleasedSeat(releasedSeat);
        return vo;
    }

    /**
     * 可取消判定（文档 9.7 第一行）。
     * <p>
     * 这里逐条判断而不是直接调 {@code RegistrationRule.canCancel}：布尔结果没法告诉用户
     * 「是因为已签到、还是因为临近开场」。判定口径仍然来自 Rule（时间窗由
     * {@code cancelDeadline} 提供），不在这里另写一套小时数。
     */
    private void checkCancelable(RegistrationRow row, LocalDateTime now) {
        if (RegistrationStatus.CHECKED_IN.name().equals(row.getStatus())) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "已签到的票不支持取消");
        }
        if (!RegistrationStatus.REGISTERED.name().equals(row.getStatus())) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID,
                    "当前状态 " + row.getStatus() + "，无法取消");
        }
        if (row.getStartTime() == null || !now.isBefore(row.getStartTime())) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "场次已开始，无法取消");
        }
        if (row.getRefundable() == null || row.getRefundable() != 1) {
            throw new BizException(ErrorCode.REFUND_NOT_ALLOWED, "该票不支持取消");
        }
        LocalDateTime deadline = registrationRule.cancelDeadline(row.getStartTime());
        if (deadline != null && !now.isBefore(deadline)) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID,
                    "开场前 " + registrationRule.cancelBeforeStartHours() + " 小时停止取消");
        }
    }

    // ==================================================================
    // 读路径
    // ==================================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<RegistrationItemVO> myRegistrations(Long userId, RegistrationQueryReq req) {
        int page = normalizePage(req.getPage());
        int size = normalizeSize(req.getSize());
        String status = normalizeStatus(req.getStatus());
        String scope = normalizeScope(req.getScope());
        LocalDateTime now = LocalDateTime.now();

        // total 与 records 共用同一套过滤条件（XML 里的 My_Filter），否则翻到最后一页会缺数据
        long total = registrationMapper.countMy(userId, status, scope, now);
        if (total == 0) {
            return PageResult.empty(page, size);
        }
        int offset = (page - 1) * size;
        List<RegistrationRow> rows = registrationMapper.selectMyPage(userId, status, scope, now, offset, size);
        return PageResult.of(RegistrationConverter.toItemList(rows, registrationRule, now), total, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationDetailVO detail(Long userId, String role, Long id) {
        RegistrationRow row = loadVisible(userId, role, id);
        return RegistrationConverter.toDetail(row, registrationRule, LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true)
    public TicketVO ticket(Long userId, String role, Long id) {
        RegistrationRow row = loadVisible(userId, role, id);
        return RegistrationConverter.toTicket(row, registrationRule);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] qrCode(Long userId, String role, Long id) {
        RegistrationRow row = loadVisible(userId, role, id);
        if (!registrationRule.canViewQrcode(row.getStatus())) {
            // 已取消/已退票：票码作废，不再是「图片不存在」，而是状态不允许（文档 9.7）
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID, "该票已失效，二维码不可用");
        }
        return TicketQrCode.png(row.getTicketCode());
    }

    /**
     * 活动报名名单（文档 9.4.7）。
     * <p>
     * 权限在 SQL 之前判：先查活动归属，再决定要不要查名单。把权限写进 SQL 的 WHERE
     * 会让「活动不存在」与「无权查看」都返回空列表，前端就没法区分该提示哪一句。
     */
    @Override
    @Transactional(readOnly = true)
    public PageResult<EventRegistrationItemVO> eventRegistrations(Long userId, String role, Long eventId,
                                                                  EventRegistrationQueryReq req) {
        Long organizerId = registrationMapper.selectEventOrganizerId(eventId);
        if (organizerId == null) {
            throw new BizException(ErrorCode.EVENT_NOT_FOUND);
        }
        if (!ROLE_ADMIN.equals(role)
                && !(ROLE_ORGANIZER.equals(role) && organizerId.equals(userId))) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        int page = normalizePage(req.getPage());
        int size = normalizeSize(req.getSize());
        String status = normalizeStatus(req.getStatus());
        String keyword = StringUtils.hasText(req.getKeyword()) ? req.getKeyword().trim() : null;

        long total = registrationMapper.countEvent(eventId, req.getSessionId(), status, keyword);
        if (total == 0) {
            return PageResult.empty(page, size);
        }
        int offset = (page - 1) * size;
        List<EventRegistrationRow> rows = registrationMapper.selectEventPage(
                eventId, req.getSessionId(), status, keyword, offset, size);
        return PageResult.of(RegistrationConverter.toEventItems(rows), total, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketCheckinRecordVO> checkinRecords(Long userId, String role, Long id) {
        // 先做归属校验再查记录：核验记录含核验员信息，不能让任意登录用户按 id 遍历。
        // 查的时候用票码而不是报名 id —— M8 的失败记录 registration_id 为 NULL，
        // 按报名 id 只能查到成功那一条，看不到「这张票被扫了几次、失败几次」
        RegistrationRow row = loadVisible(userId, role, id);
        return RegistrationConverter.toCheckinRecords(
                registrationMapper.selectCheckinRecords(row.getTicketCode()));
    }

    // ==================================================================
    // 供其他模块调用的写方法（不开事务，跟随调用方）
    // ==================================================================

    /**
     * M8 核验调用的条件更新。
     * <p>
     * 刻意**不加 @Transactional**：它必须和「写核验记录」在同一个事务里，
     * 由 CheckinServiceImpl 的 @Transactional 统一提交。若这里自己开事务
     * （默认 REQUIRED 会加入，但写成 REQUIRES_NEW 就出事），核验记录插入失败时
     * 状态已经单独提交，票就成了「签到成功但没有记录」的孤儿。
     */
    @Override
    public boolean markCheckedIn(Long registrationId, LocalDateTime checkInTime) {
        return registrationMapper.markCheckedIn(registrationId, checkInTime) == 1;
    }

    /**
     * M7 支付成功后的签发（文档 10.4.2）。
     * <p>
     * 这里刻意<b>不写 @Transactional</b>：它必须跟着支付事务走。写 {@code REQUIRES_NEW}
     * 会开一个独立事务，于是「报名已提交、订单回填失败」时票就白送了。
     * 调用方（PaymentServiceImpl）已经标了 {@code rollbackFor = Exception.class}，
     * 本方法默认 REQUIRED 会加入它的事务。
     * <p>
     * 撞唯一键的三种情况在文档 9.5 里定死，这里按索引名区分：
     * <ul>
     *   <li>{@code uk_reg_user_active_session}：同一用户在同一场次已有有效报名 → 50001，直接抛；</li>
     *   <li>{@code uk_reg_no} / {@code uk_reg_ticket_code}：单号或票码撞了 → 换号重试；</li>
     *   <li>{@code uk_reg_idempotency}：同一个订单重复签发 → 也按 50001 处理（一单一票）。</li>
     * </ul>
     */
    @Override
    public RegistrationTicket createForPaidOrder(PaidRegistrationCmd cmd) {
        LocalDateTime now = LocalDateTime.now();
        long todayCount = registrationMapper.countByDayPrefix(RegistrationCodes.dayPrefix(now));

        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            Registration registration = new Registration();
            registration.setRegistrationNo(RegistrationCodes.registrationNo(now, todayCount, attempt));
            registration.setTicketCode(RegistrationCodes.ticketCode());
            registration.setUserId(cmd.userId());
            registration.setEventId(cmd.eventId());
            registration.setSessionId(cmd.sessionId());
            registration.setTicketId(cmd.ticketId());
            registration.setQuantity(1);
            registration.setAmount(cmd.amount());
            registration.setStatus(RegistrationStatus.REGISTERED.name());
            registration.setIdempotencyKey(cmd.idemKey());
            registration.setVersion(0);

            try {
                registrationMapper.insert(registration);
                return new RegistrationTicket(registration.getId(), registration.getRegistrationNo(),
                        registration.getTicketCode(), registration.getStatus());
            } catch (DuplicateKeyException e) {
                if (isDuplicateRegistration(e)) {
                    log.warn("支付签发撞有效报名唯一键，按已报名处理 userId={} sessionId={}",
                            cmd.userId(), cmd.sessionId());
                    throw new BizException(ErrorCode.ALREADY_REGISTERED);
                }
                log.warn("单号/票码撞唯一键，换号重试第 {} 次 registrationNo={}",
                        attempt + 1, registration.getRegistrationNo());
            }
        }
        // 三次都没抢到号：不是业务问题，是号段资源异常，按系统错误报（90002）
        throw new BizException(ErrorCode.DB_ERROR, "电子票生成失败，请稍后重试");
    }

    /** 唯一键冲突是否来自「同一用户同一场次已有有效报名」（而不是单号/票码撞车） */
    private static boolean isDuplicateRegistration(DuplicateKeyException e) {
        String message = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        return message.contains("uk_reg_user_active_session") || message.contains("uk_reg_idempotency");
    }

    /**
     * M7 退款：报名 REGISTERED → REFUNDED（文档 10.4.5）。
     * <p>
     * 条件更新是本方法的全部意义：{@code WHERE status='REGISTERED'} 挡住「已签到的票被退款」
     * 与「退款并发两次」。影响 0 行返回 false，由退款 Service 抛 50003 并回滚整笔事务。
     * 同样不加事务注解，跟随退款事务。
     */
    @Override
    public boolean markRefunded(Long registrationId, LocalDateTime cancelledAt) {
        return registrationMapper.markRefunded(registrationId, cancelledAt) == 1;
    }

    // ==================================================================
    // 内部工具
    // ==================================================================

    /** 回查详情，取不到说明刚插入的记录已被删——属于数据异常，不能返回 null 给前端 */
    private RegistrationRow loadDetail(Long id) {
        RegistrationRow row = registrationMapper.selectDetailById(id);
        if (row == null) {
            throw new BizException(ErrorCode.REGISTRATION_NOT_FOUND);
        }
        return row;
    }

    /**
     * 取一条「当前用户可以看」的报名。
     * <p>
     * 先查再判而不是把权限塞进 SQL：组织者校验依赖 event_info.organizer_id，
     * 把三种身份的 OR 条件写进 WHERE 会让索引失效且难读；代价是未命中时多一次查询，
     * 在「详情/票面」这种低频读上可以接受。
     */
    private RegistrationRow loadVisible(Long userId, String role, Long id) {
        RegistrationRow row = registrationMapper.selectDetailById(id);
        if (row == null) {
            throw new BizException(ErrorCode.REGISTRATION_NOT_FOUND);
        }
        if (row.getUserId() != null && row.getUserId().equals(userId)) {
            return row;
        }
        if (ROLE_ADMIN.equals(role)) {
            return row;
        }
        if (ROLE_ORGANIZER.equals(role)
                && row.getOrganizerId() != null
                && row.getOrganizerId().equals(userId)) {
            return row;
        }
        throw new BizException(ErrorCode.FORBIDDEN);
    }

    /** 幂等键归一化：空 → null（降级为唯一键防重）；超长 → 10001（不能靠数据库截断） */
    private static String normalizeIdempotencyKey(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String key = raw.trim();
        if (key.length() > MAX_IDEMPOTENCY_KEY) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "Idempotency-Key 长度不能超过 " + MAX_IDEMPOTENCY_KEY);
        }
        return key;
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

    /** 状态非法 → 10001（严格解析，不猜） */
    private static String normalizeStatus(String status) {
        RegistrationStatus parsed = RegistrationStatus.fromCode(status);
        return parsed == null ? null : parsed.name();
    }

    /** scope 空值按默认 upcoming；非法值 → 10001，不静默当成 all（否则前端拼错参数会看到全量数据） */
    private static String normalizeScope(String scope) {
        if (!StringUtils.hasText(scope)) {
            return SCOPE_UPCOMING;
        }
        String normalized = scope.trim().toLowerCase();
        if (!SCOPES.contains(normalized)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "范围只能是 upcoming / past / all");
        }
        return normalized;
    }
}
