package com.campus.event.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.order.dto.ExpiredOrderRow;
import com.campus.event.module.order.dto.OrderItemRow;
import com.campus.event.module.order.dto.OrderRow;
import com.campus.event.module.order.dto.TicketSaleRow;
import com.campus.event.module.order.entity.OrderItem;
import com.campus.event.module.order.entity.TicketOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单主表读写（SQL 见 resources/mapper/order/OrderMapper.xml）。
 * <p>
 * 三处刻意设计，改代码前必须知道：
 * <ol>
 *   <li><b>状态变更全是条件更新</b>（{@code WHERE status = '上一状态'}），调用方按影响行数判断
 *       是否真的流转了。先查后改在并发下会让「重复支付」「重复退款」都成功（文档 10.1）。</li>
 *   <li><b>库存与名额的原子语句放在这里</b>（{@link #decreaseStock} 等四个）。
 *       严格说 ticket_type / event_session 归 M5 / M4，写操作应当走对方 Service；
 *       但那两个模块（A 板块）还没进本仓库，M7 的下单链路不能因此断掉。
 *       等 TicketService / SessionService 落地，这四个方法整体迁走、调用点替换即可——
 *       SQL 形态（{@code available_stock = available_stock - 1 WHERE available_stock >= 1}）
 *       已经是那两个 Service 内部会用的写法，迁移是复制粘贴，不会改语义。</li>
 *   <li><b>跨表 JOIN 只读</b>：活动 / 场次 / 票种 / 明细 / 报名在查询里联表取字段，
 *       不对它们做写操作（除了上面第 2 点的库存名额）。</li>
 * </ol>
 */
@Mapper
public interface OrderMapper extends BaseMapper<TicketOrder> {

    /**
     * 下单前置校验用的一次性取数：票种 + 场次 + 活动（文档 10.4.1 校验表）。
     *
     * @return 票种不存在或任一父行已删除时返回 null
     */
    TicketSaleRow selectSaleInfo(@Param("ticketTypeId") Long ticketTypeId);

    /**
     * 查「同一用户同一场次进行中的订单」（PENDING 或 PAID）。
     * <p>
     * 与 uk_order_user_active_session 是同一口径的两次实现：这里用于给出友好的 60002
     * （带已有订单 id 与截止时间），唯一键用于兜住并发下的漏网之鱼。
     */
    OrderRow selectActiveOrder(@Param("userId") Long userId, @Param("sessionId") Long sessionId);

    /** 详情/回显用：订单 + 明细 + 场次 + 活动 + 报名状态 */
    OrderRow selectRowById(@Param("id") Long id);

    /** 回调按订单号找单 */
    OrderRow selectRowByNo(@Param("orderNo") String orderNo);

    /** 我的订单分页；status 为 null 表示全部 */
    List<OrderRow> selectMyPage(@Param("userId") Long userId,
                                @Param("status") String status,
                                @Param("offset") int offset,
                                @Param("size") int size);

    /** 与 selectMyPage 共用同一套过滤条件，保证 total 与 records 对不上 */
    long countMy(@Param("userId") Long userId, @Param("status") String status);

    /** 订单明细（一单一明细，仍返回 List，便于前端统一渲染） */
    List<OrderItemRow> selectItems(@Param("orderId") Long orderId);

    /**
     * 插订单（显式 XML 而不是 BaseMapper.insert）。
     * <p>
     * 原因：{@code active_session} 是生成列，列必须由数据库算；显式列名能保证 INSERT 语句里
     * 永远不会出现它，同时让 H2 测试可以直接跑这条真实语句（BaseMapper 的 SQL 是运行时拼的，
     * 单独 parse XML 的测试里拿不到）。
     *
     * @return 影响行数；主键回填到 {@code order.id}
     */
    int insertOrder(TicketOrder order);

    /** 写明细（成交快照）。用 BaseMapper 也能插，这里显式命名是为了让调用方一眼看到「快照」二字 */
    int insertItem(OrderItem item);

    /**
     * 支付成功回填（文档 10.4.2）：条件更新 + 回填 registration_id。
     *
     * @return 1 = 本次完成支付；0 = 已被并发支付（调用方必须抛异常回滚整笔事务）
     */
    int markPaid(@Param("id") Long id,
                 @Param("payChannel") String payChannel,
                 @Param("payTime") LocalDateTime payTime,
                 @Param("registrationId") Long registrationId);

    /**
     * 通用条件流转（取消 / 超时关单 / 退款第一步都用它）。
     * <p>
     * 一个方法覆盖三种流转，而不是写三个几乎一样的 UPDATE：条件与赋值都是参数，
     * 语义由 fromStatus/toStatus 表达，改起来只有一处。
     *
     * @return 1 = 本次流转成功；0 = 当前状态不是 fromStatus（调用方按「状态已变」处理）
     */
    int updateStatus(@Param("id") Long id,
                     @Param("fromStatus") String fromStatus,
                     @Param("toStatus") String toStatus);

    /** 扣库存：available_stock >= 1 才扣，影响 0 行即售罄（文档 10.4.1） */
    int decreaseStock(@Param("ticketId") Long ticketId);

    /** 回补库存：不得超过 total_stock（ck_ticket_stock_upper 兜底） */
    int increaseStock(@Param("ticketId") Long ticketId);

    /** 占名额：booked < capacity 且场次 OPEN 才占，影响 0 行即名额满（文档 10.4.1） */
    int increaseBooked(@Param("sessionId") Long sessionId);

    /** 回补名额：booked > 0 才减，避免把计数打成负数 */
    int decreaseBooked(@Param("sessionId") Long sessionId);

    /** 超时关单扫描：PENDING 且 expire_time < now，按截止时间升序（先到期的先处理） */
    List<ExpiredOrderRow> selectExpired(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * 写操作审计（横切表，不归属任何模块）。顺序与列名照抄文档 13.4.3 的样例 SQL。
     * detail 是 JSON 字符串，长度上限 1000。
     */
    int insertAuditLog(@Param("operatorId") Long operatorId,
                       @Param("action") String action,
                       @Param("targetType") String targetType,
                       @Param("targetId") Long targetId,
                       @Param("detail") String detail);
}
