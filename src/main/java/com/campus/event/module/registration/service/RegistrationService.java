package com.campus.event.module.registration.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.registration.dto.EventRegistrationQuery;
import com.campus.event.module.registration.dto.MyRegistrationQuery;
import com.campus.event.module.registration.dto.RegistrationCreateRequest;
import com.campus.event.module.registration.vo.AgentConflictVO;
import com.campus.event.module.registration.vo.AgentMyRegistrationVO;
import com.campus.event.module.registration.vo.AgentRegistrationPreviewVO;
import com.campus.event.module.registration.vo.CancelResultVO;
import com.campus.event.module.registration.vo.CheckinRecordVO;
import com.campus.event.module.registration.vo.CheckinTicketVO;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import com.campus.event.module.registration.vo.MyRegistrationItemVO;
import com.campus.event.module.registration.vo.RegistrationCreatedVO;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.module.registration.vo.TicketVO;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * M6 报名与电子票服务，对应需求文档第 9 章。
 *
 * <p>契约（M8、M11 会直接调用，签名不要随意改）：
 * <ul>
 *   <li>免费票与实名票只走 {@link #create}；付费票由 M7 支付成功后调用同一个内部方法生成报名，
 *       对外接口不接受 PAID 票种（40007）；</li>
 *   <li>库存加减一律走 M5 的 TicketService，本模块不直接写 ticket_type；</li>
 *   <li>名额用 event_session 的条件 UPDATE 占与回补，不做「先查后改」；</li>
 *   <li>canCancel / canCheckIn 只在这里算，接口、M8、M11 共用同一口径（文档 9.7）。</li>
 * </ul>
 */
public interface RegistrationService {

    /**
     * 提交报名（文档 9.4.1）。整个过程在一个事务内：校验 → 扣库存 → 占名额 → 写报名 → 写通知。
     *
     * <p>幂等：同一个 Idempotency-Key 重复提交返回首次结果（code=0），并发下靠 uk_reg_idempotency 兜底。
     *
     * @param idempotencyKey 请求头 Idempotency-Key，必填、长度 ≤64
     * @throws com.campus.event.common.exception.BizException
     *         30005/30002/30007/30008/40001/40002/40003/40004/40005/40007/50001/10001
     */
    RegistrationCreatedVO create(RegistrationCreateRequest request, String idempotencyKey);

    /**
     * 我的票夹（文档 9.4.3），按状态与时间范围分页，canCancel / canCheckIn 由服务端算好。
     *
     * @throws com.campus.event.common.exception.BizException 20001 未登录、10001 参数非法
     */
    PageResult<MyRegistrationItemVO> myTickets(MyRegistrationQuery query);

    /**
     * 报名详情（文档 9.4.1 第 3 条），权限为本人 / 活动组织者 / ADMIN。
     *
     * @throws com.campus.event.common.exception.BizException 50002 不存在、20003 越权
     */
    RegistrationDetailVO detail(Long id);

    /**
     * 电子票票面（文档 9.4.4）：只显示姓氏，二维码内容单独由 {@link #qrcode} 出图。
     *
     * @throws com.campus.event.common.exception.BizException 50002 / 20003 / 50003 票已失效
     */
    TicketVO ticket(Long id);

    /**
     * 二维码 PNG（文档 9.4.5）：300×300、纠错级别 M、内容为 ticket_code。
     * 这是全项目唯一不套统一 JSON 外壳的接口，异常时仍返回统一 JSON。
     *
     * @throws com.campus.event.common.exception.BizException 50002 / 20003 / 50003
     */
    byte[] qrcode(Long id);

    /**
     * 取消报名（文档 9.4.6）：条件更新 + 回补名额与库存 + 写通知，同一事务。
     * 已是 CANCELLED 时返回 changed=false 而不是报错（文档 3.5 幂等约定）。
     *
     * @throws com.campus.event.common.exception.BizException 50002/50003/50004/20003
     */
    CancelResultVO cancel(Long id);

    /**
     * 活动报名名单（文档 9.4.7），权限为活动组织者本人 / ADMIN，学号与手机号脱敏。
     *
     * @throws com.campus.event.common.exception.BizException 30001 活动不存在、20003 越权
     */
    PageResult<EventRegistrationItemVO> eventRegistrations(Long eventId, EventRegistrationQuery query);

    /**
     * 一张票的核验记录（文档 9.4.7 第 8 条），M8 落地前返回空列表。
     *
     * @throws com.campus.event.common.exception.BizException 50002 / 20003
     */
    List<CheckinRecordVO> checkinRecords(Long id);

    // ---------- 以下三个方法供 M7 调用 ----------

    /**
     * 支付成功后生成报名（文档 10.4.2 第 4 步）：库存与名额在下单时已经扣过，
     * 这里只写 registration 与通知，绝不再扣一次。
     *
     * <p>仍会复检活动与场次是否还开放：下单后 15 分钟内活动被取消、场次被关闭或已开场时，
     * 支付必须整笔回滚，不能给一张已经作废的票。
     *
     * @param userId         持票人，取订单的 user_id，不取当前登录身份（回调场景没有登录态）
     * @param sessionId      订单的场次
     * @param ticketTypeId   订单明细里的票种
     * @param amount         订单金额，退票按这个金额计算
     * @param idempotencyKey 支付幂等键，用于报名侧的唯一键兜底
     * @throws com.campus.event.common.exception.BizException 30005/30002/30007/30008/50001/10004
     */
    RegistrationCreatedVO createForPaidOrder(Long userId, Long sessionId, Long ticketTypeId,
                                             BigDecimal amount, String idempotencyKey);

    /**
     * 退票时把报名置为 REFUNDED（文档 10.4.5「报名 REFUNDED」）。
     * 只接受 REGISTERED 条件更新，已签到或已退的报名影响 0 行。
     *
     * @throws com.campus.event.common.exception.BizException 50002 / 50003
     */
    void markRefunded(Long registrationId);

    /**
     * 当前用户在该场次是否已有有效报名（REGISTERED / CHECKED_IN）。
     * M7 下单前用它提前拦住「免费票已报名又要买付费票」的情况，真正兜底仍是唯一索引。
     */
    boolean hasActiveRegistration(Long sessionId);

    // ---------- 以下三个方法供 M8 现场核验调用（文档 11.4.2） ----------

    /**
     * 按票码取核验快照。票码不存在（或被逻辑删除）返回 null，由 M8 返回 INVALID / 70001。
     *
     * <p>只读，不开事务：核验的写操作由 {@link #markCheckedIn} 承担。
     */
    CheckinTicketVO findByTicketCode(String ticketCode);

    /**
     * 按报名 id 取核验快照，供 M8 的手工补签使用。报名不存在返回 null。
     */
    CheckinTicketVO findByRegistrationId(Long registrationId);

    /**
     * 核验签到（文档 11.4.2 第 6、7 步）：只把 REGISTERED 改成 CHECKED_IN，并写 check_in_time。
     *
     * <p>返回 true 表示本次调用抢到了签到权；false 表示已被他人签到或票已失效，
     * 调用方按 DUPLICATE / 70002 处理。判定与写入必须是同一条条件 UPDATE，
     * 两个检票口并发扫同一张票时只有一个能返回 true。
     */
    boolean markCheckedIn(Long registrationId);

    // ---------- 以下三个方法供 M11 智能体调用（文档 14.5.4、14.5.5） ----------

    /**
     * 报名预览：只做校验与取票面，不写库、不扣库存。
     *
     * <p>校验口径与 {@link #create} 一致：场次开放、票种可售、未重复报名、名额未满。
     * 付费票与实名票在这里就被拒——智能体不代付，也拿不到实名信息。
     *
     * @throws com.campus.event.common.exception.BizException
     *         20003 核验员角色、30005/30002/30007/30008 场次不可报、
     *         40001/40002/40003/40004/40005/40007 票种不可售、50001 已报名、10001 实名票
     */
    AgentRegistrationPreviewVO previewRegister(Long sessionId, Long ticketTypeId);

    /**
     * 本人有效报名清单（REGISTERED / CHECKED_IN），可限定场次开始日期，最多 50 条。
     *
     * <p>返回时已标好清单内部的时间冲突，模型不需要自己做区间比较。
     *
     * @throws com.campus.event.common.exception.BizException 10001 日期格式非法
     */
    AgentMyRegistrationVO listMine(String dateFrom, String dateTo);

    /**
     * 候选时间段是否与本人已有报名冲突。无冲突返回 null。
     *
     * <p>判定放在后端：模型自己比较区间容易算错，也没法在确认摘要里给出确定结论。
     */
    AgentConflictVO checkConflict(LocalDateTime start, LocalDateTime end);
}
