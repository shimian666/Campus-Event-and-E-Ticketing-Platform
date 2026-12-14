package com.campus.event.module.ticket.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.audit.enums.AuditAction;
import com.campus.event.module.audit.service.AuditService;
import com.campus.event.module.event.enums.EventStatus;
import com.campus.event.module.session.enums.SessionStatus;
import com.campus.event.module.ticket.dto.TicketStatusRequest;
import com.campus.event.module.ticket.dto.TicketStockAdjustRequest;
import com.campus.event.module.ticket.dto.TicketTypeCreateRequest;
import com.campus.event.module.ticket.dto.TicketTypeUpdateRequest;
import com.campus.event.module.ticket.entity.TicketType;
import com.campus.event.module.ticket.enums.TicketStatus;
import com.campus.event.module.ticket.enums.TicketTypeKind;
import com.campus.event.module.ticket.mapper.TicketTypeMapper;
import com.campus.event.module.ticket.service.TicketService;
import com.campus.event.module.ticket.vo.SessionContextVO;
import com.campus.event.module.ticket.vo.StockAdjustedVO;
import com.campus.event.module.ticket.vo.TicketAvailabilityVO;
import com.campus.event.module.ticket.vo.TicketCreatedVO;
import com.campus.event.module.ticket.vo.TicketSnapshotVO;
import com.campus.event.module.ticket.vo.TicketTypeVO;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 票种服务实现。
 *
 * <p>文档第 8 章的三条技术要点落在这里：
 * <ul>
 *   <li>库存只有一个真源 available_stock，加减都走 {@link TicketTypeMapper} 里带条件的原子 UPDATE，
 *       用影响行数判成败，从不「先 SELECT 再 SET」（文档 8.4.2）；</li>
 *   <li>容量校验只在新建与调库存时做一次：{@code SUM(total_stock) + 本次 ≤ event_session.capacity}，
 *       报名阶段不再校验，因为报名扣的是 available_stock，天然受总库存与两条 CHECK 约束限制；</li>
 *   <li>status 只用于展示与拦截下架，售罄标记按余量单向维护，不参与「有没有票」的判断。</li>
 * </ul>
 *
 * <p>权限口径：维护类接口是「场次所属活动的组织者本人 / ADMIN」，判定在 {@link #requireWritableSession}；
 * 读接口区分「公开可见」与「仅本人与管理员可见」，判定在 {@link #visible}。
 */
@Service
public class TicketServiceImpl implements TicketService {

    /** 审计目标类型，与 AuditService 的注释口径一致 */
    private static final String AUDIT_TARGET = "TICKET_TYPE";

    private final TicketTypeMapper ticketTypeMapper;
    private final AuditService auditService;

    public TicketServiceImpl(TicketTypeMapper ticketTypeMapper, AuditService auditService) {
        this.ticketTypeMapper = ticketTypeMapper;
        this.auditService = auditService;
    }

    @Override
    public List<TicketTypeVO> listBySession(Long sessionId) {
        SessionContextVO context = requireSessionContext(sessionId);
        if (hiddenForRead(context) && !privileged(context)) {
            // 草稿与已取消活动的票种对外等同不存在，避免暴露活动存在（与 M4 的场次口径一致）
            throw new BizException(ErrorCode.SESSION_NOT_FOUND);
        }

        boolean seeAll = privileged(context);
        List<TicketType> tickets = ticketTypeMapper.selectList(Wrappers.<TicketType>lambdaQuery()
                .eq(TicketType::getSessionId, sessionId)
                .ne(!seeAll, TicketType::getStatus, TicketStatus.OFFLINE)
                .orderByAsc(TicketType::getId));
        return tickets.stream().map(TicketTypeVO::of).toList();
    }

    @Override
    public TicketTypeVO detail(Long id) {
        TicketType ticket = requireTicket(id);
        SessionContextVO context = ticketTypeMapper.selectSessionContext(ticket.getSessionId());
        if (context == null || !visible(context)) {
            throw new BizException(ErrorCode.TICKET_NOT_FOUND);
        }
        return TicketTypeVO.of(ticket);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketCreatedVO create(Long sessionId, TicketTypeCreateRequest request) {
        SessionContextVO context = requireWritableSession(sessionId);

        String name = request.getName().trim();
        ensureNameUnique(sessionId, name, null);
        validatePrice(request.getType(), request.getPrice());
        validateWindow(request.getSaleStart(), request.getSaleEnd());

        // 容量校验：已分配票量 + 本次总量不得超过场次名额（文档 8.4.1）
        int allocated = ticketTypeMapper.sumTotalStock(sessionId, null);
        ensureWithinCapacity(context, (long) allocated + request.getTotalStock());

        TicketType ticket = new TicketType();
        ticket.setEventId(context.getEventId());
        ticket.setSessionId(sessionId);
        ticket.setName(name);
        ticket.setType(request.getType());
        ticket.setPrice(request.getPrice());
        ticket.setTotalStock(request.getTotalStock());
        ticket.setAvailableStock(request.getTotalStock());
        ticket.setSaleStart(request.getSaleStart());
        ticket.setSaleEnd(request.getSaleEnd());
        ticket.setRefundable(normalizeRefundable(request.getRefundable()));
        ticket.setStatus(TicketStatus.ON_SALE);
        ticketTypeMapper.insert(ticket);

        return new TicketCreatedVO(ticket.getId(), ticket.getAvailableStock());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, TicketTypeUpdateRequest request) {
        TicketType ticket = requireTicket(id);
        requireWritableSession(ticket.getSessionId());

        String name = request.getName() == null ? ticket.getName() : request.getName().trim();
        if (name.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "票种名称不能为空");
        }
        if (!name.equals(ticket.getName())) {
            ensureNameUnique(ticket.getSessionId(), name, id);
        }

        BigDecimal price = request.getPrice() == null ? ticket.getPrice() : request.getPrice();
        validatePrice(ticket.getType(), price);

        LocalDateTime saleStart = request.getSaleStart() == null ? ticket.getSaleStart() : request.getSaleStart();
        LocalDateTime saleEnd = request.getSaleEnd() == null ? ticket.getSaleEnd() : request.getSaleEnd();
        validateWindow(saleStart, saleEnd);

        // 只回写这四个字段：total_stock / available_stock 必须留给原子 UPDATE，整行回写会把并发扣减冲掉
        TicketType patch = new TicketType();
        patch.setId(id);
        patch.setName(name);
        patch.setPrice(price);
        patch.setSaleStart(saleStart);
        patch.setSaleEnd(saleEnd);
        patch.setRefundable(request.getRefundable() == null
                ? ticket.getRefundable()
                : normalizeRefundable(request.getRefundable()));
        ticketTypeMapper.updateById(patch);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StockAdjustedVO adjustStock(Long id, TicketStockAdjustRequest request) {
        int delta = request.getDelta();
        if (delta == 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "调整数量不能为 0");
        }

        TicketType ticket = requireTicket(id);
        SessionContextVO context = requireWritableSession(ticket.getSessionId());

        int total = nullSafe(ticket.getTotalStock());
        int available = nullSafe(ticket.getAvailableStock());
        int newTotal = total + delta;
        if (newTotal < 0 || available + delta < 0) {
            // 减量超过剩余：报剩余而不是报总库存，用户要的是「还能减多少」（文档 8.4.3）
            throw new BizException(ErrorCode.STOCK_NOT_ENOUGH, "可用库存不足，当前仅剩 " + available + " 张");
        }

        int others = ticketTypeMapper.sumTotalStock(ticket.getSessionId(), id);
        ensureWithinCapacity(context, (long) others + newTotal);

        if (ticketTypeMapper.adjustStock(id, delta) == 0) {
            // 校验到写入之间余票被并发扣走，条件 UPDATE 影响 0 行
            throw new BizException(ErrorCode.STOCK_NOT_ENOUGH, "可用库存不足，当前仅剩 " + available + " 张");
        }
        ticketTypeMapper.syncSoldOutStatus(id);

        String detail = "{\"totalStock\":\"" + total + " -> " + newTotal + "\","
                + "\"availableStock\":\"" + available + " -> " + (available + delta) + "\","
                + "\"reason\":\"" + escapeJson(request.getReason()) + "\"}";
        auditService.record(AuditAction.TICKET_STOCK_ADJUST, AUDIT_TARGET, id, detail);

        return new StockAdjustedVO(id, newTotal, available + delta);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, TicketStatusRequest request) {
        TicketStatus target = request.getStatus();
        if (target == TicketStatus.SOLD_OUT) {
            throw new BizException(ErrorCode.PARAM_INVALID, "售罄状态由系统按库存自动维护，不支持手工设置");
        }

        TicketType ticket = requireTicket(id);
        requireWritableSession(ticket.getSessionId());

        if (ticket.getStatus() == target) {
            return;
        }
        if (target == TicketStatus.ON_SALE && nullSafe(ticket.getAvailableStock()) <= 0) {
            throw new BizException(ErrorCode.STOCK_NOT_ENOUGH, "该票种库存为 0，请先调整库存再上架");
        }
        ticketTypeMapper.updateStatus(id, target);
    }

    @Override
    public TicketAvailabilityVO availability(Long id) {
        // 文档 8.3 第 7 条：余量接口要求登录，它是 M11 工具与详情页轮询的数据源
        CurrentUser.require();

        TicketType ticket = requireTicket(id);
        SessionContextVO context = ticketTypeMapper.selectSessionContext(ticket.getSessionId());
        if (context == null || !visible(context)) {
            throw new BizException(ErrorCode.TICKET_NOT_FOUND);
        }

        TicketAvailabilityVO vo = new TicketAvailabilityVO();
        vo.setTicketTypeId(ticket.getId());
        vo.setName(ticket.getName());
        vo.setPrice(ticket.getPrice());
        vo.setTotalStock(ticket.getTotalStock());
        vo.setAvailableStock(ticket.getAvailableStock());
        vo.setSaleStart(ticket.getSaleStart());
        vo.setSaleEnd(ticket.getSaleEnd());
        applyOnSale(vo, ticket);
        return vo;
    }

    @Override
    public TicketSnapshotVO requireBookable(Long ticketTypeId, Long sessionId) {
        TicketType ticket = requireTicket(ticketTypeId);

        if (ticket.getStatus() == TicketStatus.OFFLINE) {
            throw new BizException(ErrorCode.TICKET_OFFLINE);
        }
        if (sessionId != null && !sessionId.equals(ticket.getSessionId())) {
            throw new BizException(ErrorCode.TICKET_SESSION_MISMATCH);
        }

        LocalDateTime now = LocalDateTime.now();
        if (ticket.getSaleStart() != null && now.isBefore(ticket.getSaleStart())) {
            throw new BizException(ErrorCode.SALE_WINDOW_CLOSED, "该票种尚未开售");
        }
        if (ticket.getSaleEnd() != null && now.isAfter(ticket.getSaleEnd())) {
            throw new BizException(ErrorCode.SALE_WINDOW_CLOSED, "该票种已停止售卖");
        }
        if (nullSafe(ticket.getAvailableStock()) <= 0) {
            throw new BizException(ErrorCode.STOCK_NOT_ENOUGH);
        }

        return new TicketSnapshotVO(ticket.getId(),
                ticket.getEventId(),
                ticket.getSessionId(),
                ticket.getName(),
                ticket.getType(),
                ticket.getPrice(),
                Integer.valueOf(1).equals(ticket.getRefundable()),
                nullSafe(ticket.getAvailableStock()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void decreaseStock(Long ticketTypeId) {
        if (ticketTypeMapper.decreaseStock(ticketTypeId) == 0) {
            throw new BizException(ErrorCode.STOCK_NOT_ENOUGH);
        }
        // 余量归零顺手置 SOLD_OUT，只影响展示，不影响任何判断
        ticketTypeMapper.syncSoldOutStatus(ticketTypeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void increaseStock(Long ticketTypeId) {
        if (ticketTypeMapper.increaseStock(ticketTypeId) == 0) {
            // 余票已等于总库存还来回补，说明上游重复退票或重复关单，属于数据不一致
            throw new BizException(ErrorCode.INTERNAL_ERROR,
                    "库存回补失败：票种 " + ticketTypeId + " 的余票已等于总库存");
        }
        ticketTypeMapper.syncSoldOutStatus(ticketTypeId);
    }

    // ---------- 校验 ----------

    private void validatePrice(TicketTypeKind type, BigDecimal price) {
        BigDecimal value = price == null ? BigDecimal.ZERO : price;
        if (type == TicketTypeKind.FREE && value.compareTo(BigDecimal.ZERO) != 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "免费票的价格必须为 0.00");
        }
    }

    /** 售卖窗口：可全空（立即开售、不设停售），填了就要求 start &lt; end（文档 8.4.1）。 */
    private void validateWindow(LocalDateTime saleStart, LocalDateTime saleEnd) {
        if (saleStart != null && saleEnd != null && !saleStart.isBefore(saleEnd)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "开售时间必须早于停售时间");
        }
    }

    private void ensureNameUnique(Long sessionId, String name, Long excludeId) {
        Long count = ticketTypeMapper.selectCount(Wrappers.<TicketType>lambdaQuery()
                .eq(TicketType::getSessionId, sessionId)
                .eq(TicketType::getName, name)
                .ne(excludeId != null, TicketType::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "同一场次内票种名称不能重复");
        }
    }

    /** 票种库存总量不得超过场次名额，文案按文档 8.4.1 的错误示例带出两个数字。 */
    private void ensureWithinCapacity(SessionContextVO context, long totalStock) {
        int capacity = context.getCapacity() == null ? 0 : context.getCapacity();
        if (totalStock > capacity) {
            throw new BizException(ErrorCode.STOCK_OVER_CAPACITY,
                    "票种库存总量（" + totalStock + "）超过场次名额（" + capacity + "）");
        }
    }

    private int normalizeRefundable(Integer refundable) {
        if (refundable == null) {
            return 1;
        }
        if (refundable != 0 && refundable != 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "refundable 只能为 0 或 1");
        }
        return refundable;
    }

    /** onSale 的四个条件与对应原因，顺序即提示优先级（文档 8.4.4）。 */
    private void applyOnSale(TicketAvailabilityVO vo, TicketType ticket) {
        LocalDateTime now = LocalDateTime.now();
        if (ticket.getStatus() == TicketStatus.OFFLINE) {
            vo.setOnSale(false);
            vo.setReason("已下架");
        } else if (ticket.getSaleStart() != null && now.isBefore(ticket.getSaleStart())) {
            vo.setOnSale(false);
            vo.setReason("未开售");
        } else if (ticket.getSaleEnd() != null && now.isAfter(ticket.getSaleEnd())) {
            vo.setOnSale(false);
            vo.setReason("已停售");
        } else if (nullSafe(ticket.getAvailableStock()) <= 0) {
            vo.setOnSale(false);
            vo.setReason("已售罄");
        } else {
            vo.setOnSale(true);
            vo.setReason(null);
        }
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "'");
    }

    // ---------- 读取与权限 ----------

    private TicketType requireTicket(Long id) {
        TicketType ticket = ticketTypeMapper.selectById(id);
        if (ticket == null) {
            throw new BizException(ErrorCode.TICKET_NOT_FOUND);
        }
        return ticket;
    }

    private SessionContextVO requireSessionContext(Long sessionId) {
        SessionContextVO context = ticketTypeMapper.selectSessionContext(sessionId);
        if (context == null) {
            throw new BizException(ErrorCode.SESSION_NOT_FOUND);
        }
        return context;
    }

    /**
     * 维护类接口的统一入口：场次必须存在且可维护，当前用户是活动组织者本人或管理员。
     */
    private SessionContextVO requireWritableSession(Long sessionId) {
        SessionContextVO context = requireSessionContext(sessionId);

        LoginUser user = CurrentUser.require();
        if (!user.isAdmin() && !Objects.equals(context.getOrganizerId(), user.id())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        if (EventStatus.FINISHED.name().equals(context.getEventStatus())
                || EventStatus.CANCELLED.name().equals(context.getEventStatus())) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "已结束或已取消的活动不可维护票种");
        }
        if (SessionStatus.FINISHED.name().equals(context.getSessionStatus())) {
            throw new BizException(ErrorCode.EVENT_STATUS_INVALID, "已结束的场次不可维护票种");
        }
        return context;
    }

    /** 草稿与已取消的活动，票种对外不可见（匿名与普通用户视角）。 */
    private boolean hiddenForRead(SessionContextVO context) {
        return EventStatus.DRAFT.name().equals(context.getEventStatus())
                || EventStatus.CANCELLED.name().equals(context.getEventStatus());
    }

    private boolean privileged(SessionContextVO context) {
        LoginUser user = CurrentUser.get();
        return user != null && (user.isAdmin() || Objects.equals(context.getOrganizerId(), user.id()));
    }

    /**
     * 可见 = 活动不是隐藏态，或当前用户是组织者本人 / 管理员。
     *
     * <p>下架票种特意不算「不存在」：详情与余量接口要把「已下架」作为 reason 说明给用户，
     * 只有列表对普通用户过滤掉 OFFLINE。
     */
    private boolean visible(SessionContextVO context) {
        return privileged(context) || !hiddenForRead(context);
    }

    private int nullSafe(Integer value) {
        return value == null ? 0 : value;
    }
}
