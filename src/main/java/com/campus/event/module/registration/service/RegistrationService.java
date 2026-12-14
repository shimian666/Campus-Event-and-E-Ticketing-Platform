package com.campus.event.module.registration.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.registration.dto.EventRegistrationQuery;
import com.campus.event.module.registration.dto.MyRegistrationQuery;
import com.campus.event.module.registration.dto.RegistrationCreateRequest;
import com.campus.event.module.registration.vo.CancelResultVO;
import com.campus.event.module.registration.vo.CheckinRecordVO;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import com.campus.event.module.registration.vo.MyRegistrationItemVO;
import com.campus.event.module.registration.vo.RegistrationCreatedVO;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.module.registration.vo.TicketVO;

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
}
