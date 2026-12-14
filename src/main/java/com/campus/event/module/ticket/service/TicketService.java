package com.campus.event.module.ticket.service;

import com.campus.event.module.ticket.dto.TicketStatusRequest;
import com.campus.event.module.ticket.dto.TicketStockAdjustRequest;
import com.campus.event.module.ticket.dto.TicketTypeCreateRequest;
import com.campus.event.module.ticket.dto.TicketTypeUpdateRequest;
import com.campus.event.module.ticket.vo.StockAdjustedVO;
import com.campus.event.module.ticket.vo.TicketAvailabilityVO;
import com.campus.event.module.ticket.vo.TicketCreatedVO;
import com.campus.event.module.ticket.vo.TicketSnapshotVO;
import com.campus.event.module.ticket.vo.TicketTypeVO;

import java.util.List;

/**
 * 票种与库存服务，对应需求文档第 8 章 M5。
 *
 * <p>契约（M6、M7、M11 会直接调用，签名不要随意改）：
 * <ul>
 *   <li>库存只有一个真源 {@code ticket_type.available_stock}；
 *       {@link #decreaseStock} 与 {@link #increaseStock} 是它唯一的入出口，
 *       其他模块不得自己写 ticket_type；</li>
 *   <li>报名 / 下单前先调 {@link #requireBookable} 做可售校验并取票面快照，
 *       通过后再扣库存——校验与扣减是两步，扣减那一步才是并发下的最终判定；</li>
 *   <li>维护类方法的口径统一为「场次所属活动的组织者本人 / ADMIN」，
 *       判定在实现类内完成，Controller 只做角色粗筛。</li>
 * </ul>
 */
public interface TicketService {

    /**
     * 场次下的票种列表（文档 8.3 第 1 条）。
     * 匿名可读，但草稿与已取消活动的票种对外等同不存在；下架票种只对本人与管理员可见。
     *
     * @throws com.campus.event.common.exception.BizException 30005 场次不存在或不可见
     */
    List<TicketTypeVO> listBySession(Long sessionId);

    /**
     * 票种详情（文档 8.3 第 2 条）。活动层面的可见性与列表一致；
     * 下架票种仍然返回（status=OFFLINE），前端据此解释「为什么不能报名」。
     *
     * @throws com.campus.event.common.exception.BizException 40001 不存在或不可见
     */
    TicketTypeVO detail(Long id);

    /**
     * 创建票种（文档 8.4.1）。校验顺序：场次归属与状态 → 名称 → 类型与价格 → 售卖窗口 → 容量。
     *
     * @throws com.campus.event.common.exception.BizException 30005 / 20003 / 30002 / 10001 / 40006
     */
    TicketCreatedVO create(Long sessionId, TicketTypeCreateRequest request);

    /**
     * 修改票种（文档 8.4.2）：名称、价格、售卖窗口、可退标记；类型与库存不在其中。
     *
     * @throws com.campus.event.common.exception.BizException 40001 / 20003 / 30002 / 10001
     */
    void update(Long id, TicketTypeUpdateRequest request);

    /**
     * 增减库存（文档 8.4.3）。减量不得超过剩余库存，加量后总量不得越过场次名额；
     * 每次调整都写一条 TICKET_STOCK_ADJUST 审计。
     *
     * @throws com.campus.event.common.exception.BizException 40001 / 20003 / 30002 / 40002 / 40006 / 10001
     */
    StockAdjustedVO adjustStock(Long id, TicketStockAdjustRequest request);

    /**
     * 上架 / 下架（文档 8.3 第 6 条）。售罄状态由系统维护，手工只能设 ON_SALE 与 OFFLINE。
     *
     * @throws com.campus.event.common.exception.BizException 40001 / 10001 / 40002
     */
    void changeStatus(Long id, TicketStatusRequest request);

    /**
     * 实时余量与可售判断（文档 8.4.4），要求登录。
     *
     * @throws com.campus.event.common.exception.BizException 20001 未登录、40001 不存在或不可见
     */
    TicketAvailabilityVO availability(Long id);

    // ---------- 以下三个方法供 M6 / M7 调用 ----------

    /**
     * 报名 / 下单前的可售校验，通过则返回票面快照。
     * 依次校验：票种存在、未下架、与场次匹配、在售卖窗口内、有余票。
     * 这里不锁库存，真正的判定在 {@link #decreaseStock} 的影响行数上。
     *
     * @param ticketTypeId 票种 id
     * @param sessionId    前端提交的场次 id，用于防「拿 A 场的票报 B 场」；可空表示不校验
     * @throws com.campus.event.common.exception.BizException 40001 / 40004 / 40005 / 40003 / 40002
     */
    TicketSnapshotVO requireBookable(Long ticketTypeId, Long sessionId);

    /**
     * 扣 1 张库存，由 M6 报名与 M7 下单调用。影响 0 行即售罄，抛 40002 让事务回滚。
     *
     * @throws com.campus.event.common.exception.BizException 40002
     */
    void decreaseStock(Long ticketTypeId);

    /**
     * 回补 1 张库存，由 M6 取消报名、M7 关单与退票调用。
     * 余票已等于总库存时抛 90001：那说明有人多回补了一次，属于数据不一致，不能静默吞掉。
     *
     * @throws com.campus.event.common.exception.BizException 90001
     */
    void increaseStock(Long ticketTypeId);
}
