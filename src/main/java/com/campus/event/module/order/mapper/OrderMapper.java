package com.campus.event.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.module.order.entity.TicketOrder;
import com.campus.event.module.order.enums.OrderStatus;
import com.campus.event.module.order.vo.OrderContextVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderListItemVO;
import com.campus.event.module.order.vo.RefundContextVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * ticket_order 的读写入口。
 *
 * <p>三条并发相关的固定写法（文档 10.1、10.7）：
 * <ul>
 *   <li>{@link #markPaid} / {@link #markCancelled} / {@link #markExpired} / {@link #markRefunded}
 *       全部是带上一状态条件的 UPDATE，影响 0 行即非法流转，绝不先查后改；</li>
 *   <li>{@link #bookSeat} / {@link #releaseSeat} 的 SQL 与 M6 的 RegistrationMapper 相同但各自独立：
 *       模块边界内不互相调 Mapper，重复两条 UPDATE 换取依赖方向干净；</li>
 *   <li>{@link #selectExpireIds} 走 idx_order_status_expire，按 id 升序，保证多实例下加锁顺序一致。</li>
 * </ul>
 */
@Mapper
public interface OrderMapper extends BaseMapper<TicketOrder> {

    /** 下单事务的场次快照：活动与场次状态、名额、时间一次取齐。 */
    OrderContextVO selectOrderContext(@Param("sessionId") Long sessionId);

    /** 当前分钟内已存在的订单条数，只作 order_no 序号的种子。 */
    long countByMinute(@Param("minute") LocalDateTime minute);

    /** 同一用户同一场次进行中（PENDING / PAID）的订单，用于提前给出 60002。 */
    TicketOrder selectActiveByUserAndSession(@Param("userId") Long userId, @Param("sessionId") Long sessionId);

    /** 订单详情：id 与 orderNo 二选一，回调按 orderNo 定位。 */
    OrderDetailVO selectDetail(@Param("id") Long id, @Param("orderNo") String orderNo);

    /** 我的订单分页，按状态可选过滤。 */
    IPage<OrderListItemVO> selectMyPage(IPage<?> page,
                                        @Param("userId") Long userId,
                                        @Param("status") OrderStatus status);

    /** 占一个名额，影响 0 行说明名额已满或场次被并发关闭。 */
    int bookSeat(@Param("sessionId") Long sessionId);

    /** 回补一个名额，带 booked &gt; 0 防止重复回补把计数减成负数。 */
    int releaseSeat(@Param("sessionId") Long sessionId);

    /** PENDING → PAID 并回填报名 id，影响 0 行说明已被并发支付或已关单。 */
    int markPaid(@Param("id") Long id,
                 @Param("registrationId") Long registrationId,
                 @Param("channel") String channel);

    /** PENDING → CANCELLED；userId 为 null 表示管理员代操作，不过滤归属。 */
    int markCancelled(@Param("id") Long id, @Param("userId") Long userId);

    /** PENDING → EXPIRED，带 expire_time &lt; NOW()，与定时任务的扫描条件同口径。 */
    int markExpired(@Param("id") Long id);

    /** PAID → REFUNDED。 */
    int markRefunded(@Param("id") Long id);

    /** 退款判定所需的快照（文档 10.4.5 的校验表）。 */
    RefundContextVO selectRefundContext(@Param("id") Long id);

    /** 超时未支付的一批订单 id，批大小由调用方限定（文档 18.2：200）。 */
    List<Long> selectExpireIds(@Param("limit") int limit);
}
