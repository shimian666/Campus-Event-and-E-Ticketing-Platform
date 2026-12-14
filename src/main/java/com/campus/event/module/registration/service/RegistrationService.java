package com.campus.event.module.registration.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.registration.dto.CreateRegistrationReq;
import com.campus.event.module.registration.dto.EventRegistrationQueryReq;
import com.campus.event.module.registration.dto.PaidRegistrationCmd;
import com.campus.event.module.registration.dto.RegistrationQueryReq;
import com.campus.event.module.registration.dto.RegistrationTicket;
import com.campus.event.module.registration.vo.CancelRegistrationVO;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import com.campus.event.module.registration.vo.RegistrationCreateVO;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.module.registration.vo.RegistrationItemVO;
import com.campus.event.module.registration.vo.TicketCheckinRecordVO;
import com.campus.event.module.registration.vo.TicketVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * M6 报名与电子票（文档第 9 章）——8 个对外接口 + 3 个供其他模块调用的写方法。
 * <p>
 * 写路径共五条，事务归属各不相同，这一点比方法本身更重要：
 * <ul>
 *   <li>{@link #create} / {@link #cancel}：<b>自己开事务</b>，因为它们是完整的业务动作；</li>
 *   <li>{@link #markCheckedIn}（M8）/ {@link #createForPaidOrder}（M7）/ {@link #markRefunded}（M7）：
 *       <b>不开事务</b>，必须跟随调用方，否则上下游会半途提交。</li>
 * </ul>
 * registration 表的写操作全部留在这个 Service 里，M7 / M8 一律通过这里改，不直接动表
 * （文档 2.4.3「写只走对方 Service」）。
 */
public interface RegistrationService {

    // ===================== 对外接口 =====================

    /**
     * 提交报名（文档 9.4.1 / 9.5）：免费票与实名票走这里，付费票必须走订单。
     * <p>
     * 事务内顺序固定：幂等预检 → 场次与票种校验 → 扣库存 → 占名额 → 写报名 → 发通知。
     * 先扣库存再插报名，是为了让两把锁按固定顺序获取，避免与 M7 下单互相死锁。
     *
     * @param idempotencyKey 请求头 Idempotency-Key；同一个键重复提交返回首次结果而不是报错
     */
    RegistrationCreateVO create(Long userId, CreateRegistrationReq req, String idempotencyKey);

    /** 我的票夹（文档 9.4.3）：可按状态与时间范围筛选，分页 */
    PageResult<RegistrationItemVO> myRegistrations(Long userId, RegistrationQueryReq req);

    /** 报名详情：本人 / 该活动的组织者 / ADMIN 可见，其余 20003 */
    RegistrationDetailVO detail(Long userId, String role, Long id);

    /** 电子票票面：姓名脱敏，取消后不下发票码（文档 9.4.4） */
    TicketVO ticket(Long userId, String role, Long id);

    /** 二维码 PNG 字节流（文档 9.4.5）；票已作废时抛 50003 */
    byte[] qrCode(Long userId, String role, Long id);

    /**
     * 取消报名（文档 9.4.6 / 9.6）：置 CANCELLED 并回补名额与库存。
     * <p>
     * 付费票不走这里（要回补资金，必须走 M7 退款），返回 50004 并带上 orderId。
     * 取消后票码作废且不复用，重新报名会生成新的报名与新的票码。
     */
    CancelRegistrationVO cancel(Long userId, String role, Long id);

    /** 活动报名名单（文档 9.4.7）：组织者本人 / ADMIN；学号中段脱敏 */
    PageResult<EventRegistrationItemVO> eventRegistrations(Long userId, String role, Long eventId,
                                                           EventRegistrationQueryReq req);

    /** 单张票的核验记录：本人 / 该活动组织者 / ADMIN */
    List<TicketCheckinRecordVO> checkinRecords(Long userId, String role, Long id);

    // ===================== 供其他模块调用 =====================

    /**
     * M8 核验专用：把报名从 REGISTERED 原子地改成 CHECKED_IN（文档 11.4.2 步骤 6）。
     * <p>
     * **条件更新是并发防线的核心**：{@code WHERE status = 'REGISTERED'} 保证两个检票口
     * 同时扫同一张票时只有一个请求能影响 1 行，另一个拿到 0 行，按「已签到」处理。
     * 不能用「先查状态再更新」——两次数据库访问之间就是并发窗口。
     * <p>
     * 本方法**不加事务注解**，必须跟随调用方（核验事务）的事务提交/回滚，
     * 否则「核验记录插入失败」时状态会单独提交出去。
     *
     * @return true = 本次抢到了签到权；false = 已被别人抢先签到（或票已不是 REGISTERED）
     */
    boolean markCheckedIn(Long registrationId, LocalDateTime checkInTime);

    /**
     * M7 支付成功后签发电子票（文档 10.4.2「生成报名（复用 M6 内部方法，但不再扣库存）」）。
     * <p>
     * <b>不扣库存、不占名额</b>：这两件事在下单时就做完了（文档 10.1 的设计链：
     * 下单占库存 → 15 分钟未付 → 定时关单并回补），支付时再扣一次等于双扣。
     * 因此本方法只做三件事：生成 registration_no / ticket_code、落一条 REGISTERED 报名、
     * 返回票码。
     * <p>
     * 事务：<b>必须跟随调用方（支付事务）</b>，所以只标 {@code rollbackFor}、不另开 REQUIRES_NEW。
     * 支付时「插报名 + 回填订单」是一笔原子操作，任何一步失败都要一起回滚，
     * 否则会出现「报名有票、订单还是 PENDING」或反过来「钱付了没有票」。
     *
     * @param cmd 订单侧算好的入参（金额取成交价，不是票种现价）
     * @return 新建报名的最小信息（id / 单号 / 票码 / 状态）
     */
    RegistrationTicket createForPaidOrder(PaidRegistrationCmd cmd);

    /**
     * M7 退款时把报名置为 REFUNDED（文档 10.4.5 退款事务第二步）。
     * <p>
     * 与 {@link #markCheckedIn} 同一套路：条件更新 {@code WHERE status='REGISTERED'}，
     * 影响 0 行说明报名已被签到或已被退，调用方据此回滚整笔退款。
     * 不加事务注解，跟随退款事务——退款是五步一组，任何一步单独提交都会留下对不上的数据。
     *
     * @param cancelledAt 退票时间，写进 registration.cancelled_at
     * @return true = 本次退票成功；false = 报名已不是 REGISTERED
     */
    boolean markRefunded(Long registrationId, LocalDateTime cancelledAt);
}
