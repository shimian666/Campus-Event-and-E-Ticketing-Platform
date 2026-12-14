package com.campus.event.module.registration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.module.registration.entity.Registration;
import com.campus.event.module.registration.enums.RegistrationStatus;
import com.campus.event.module.registration.vo.AgentConflictVO;
import com.campus.event.module.registration.vo.AgentRegistrationVO;
import com.campus.event.module.registration.vo.BookingContextVO;
import com.campus.event.module.registration.vo.CheckinRecordVO;
import com.campus.event.module.registration.vo.CheckinTicketVO;
import com.campus.event.module.registration.vo.EventRegistrationItemVO;
import com.campus.event.module.registration.vo.MyRegistrationItemVO;
import com.campus.event.module.registration.vo.RegistrationDetailVO;
import com.campus.event.module.registration.vo.UserIdentityVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * registration 的读写入口。
 *
 * <p>三条并发相关的固定写法（文档 9.5）：
 * <ul>
 *   <li>{@link #bookSeat}：名额用 {@code booked = booked + 1} 的条件 UPDATE 占，
 *       影响 0 行即「名额已满或场次被并发关闭」；</li>
 *   <li>{@link #cancel}：取消用条件 UPDATE（status = 'REGISTERED' 且属于本人），
 *       影响 0 行即状态已被改动，绝不先查后改；</li>
 *   <li>{@link #releaseSeat}：回补同样带 {@code booked > 0}，重复回补影响 0 行而不是把计数减成负数。</li>
 * </ul>
 * 库存的加减不在这里，统一走 M5 的 TicketService（唯一入口）。
 */
@Mapper
public interface RegistrationMapper extends BaseMapper<Registration> {

    /**
     * 报名事务的场次快照：场次状态、开始时间、名额、活动状态与归属一次取齐。
     * 场次或活动已逻辑删除时返回 null。
     */
    BookingContextVO selectBookingContext(@Param("sessionId") Long sessionId);

    /** 占一个名额，影响 0 行说明名额已满或场次已关闭。 */
    int bookSeat(@Param("sessionId") Long sessionId);

    /** 回补一个名额，影响 0 行说明计数异常，调用方按数据不一致处理。 */
    int releaseSeat(@Param("sessionId") Long sessionId);

    /** 幂等预检：同一 Idempotency-Key 已存在则返回首次记录。 */
    Registration selectByIdempotencyKey(@Param("key") String key);

    /** 同一用户同一场次的有效报名（REGISTERED / CHECKED_IN），用于提前给出 50001。 */
    Registration selectActiveByUserAndSession(@Param("userId") Long userId, @Param("sessionId") Long sessionId);

    /** 当日报名条数，只作为 registration_no 序号的种子，在当天第一次取号时调用一次。 */
    long countByDay(@Param("day") LocalDate day);

    /** 报名详情（含活动、场次、票种与归属），详情页与取消校验共用。 */
    RegistrationDetailVO selectDetail(@Param("id") Long id);

    /** 账号资料里的实名信息，实名票校验与票面脱敏用。 */
    UserIdentityVO selectUserIdentity(@Param("userId") Long userId);

    /** 我的票夹，按 scope 决定时间过滤与排序方向。 */
    IPage<MyRegistrationItemVO> selectMyPage(IPage<?> page,
                                            @Param("userId") Long userId,
                                            @Param("status") RegistrationStatus status,
                                            @Param("scope") String scope);

    /** 活动报名名单，分页与筛选条件都在 XML 内。 */
    IPage<EventRegistrationItemVO> selectEventPage(IPage<?> page,
                                                   @Param("eventId") Long eventId,
                                                   @Param("sessionId") Long sessionId,
                                                   @Param("status") RegistrationStatus status,
                                                   @Param("keyword") String keyword);

    /** 条件取消：只有 REGISTERED 且属于本人（或管理员代操作时传入持票人 id）才会命中。 */
    int cancel(@Param("id") Long id, @Param("userId") Long userId);

    /** 活动组织者 id，名单接口的权限判定用；活动不存在返回 null。 */
    Long selectOrganizerId(@Param("eventId") Long eventId);

    /**
     * 该报名对应的订单 id，取消付费票时回带给前端跳转退票。
     * M7 未落地前恒为 null，SQL 用 LEFT JOIN 不会因表里没数据而报错。
     */
    Long selectOrderIdByRegistration(@Param("registrationId") Long registrationId);

    /** 一张票的全部核验记录，M8 落地后才会有数据。 */
    List<CheckinRecordVO> selectCheckinRecords(@Param("registrationId") Long registrationId);

    /**
     * 退票：把 REGISTERED 置为 REFUNDED（文档 10.4.5）。
     * 只命中 REGISTERED，已签到（已消费）与已取消的报名影响 0 行。
     */
    int refund(@Param("id") Long id);

    // ---------- 以下三个方法供 M8 现场核验调用（文档 11.4.2） ----------

    /** 按票码取核验快照，票码不存在或报名已逻辑删除返回 null。 */
    CheckinTicketVO selectCheckinTicketByCode(@Param("ticketCode") String ticketCode);

    /** 按报名 id 取核验快照，手工补签用。 */
    CheckinTicketVO selectCheckinTicketById(@Param("registrationId") Long registrationId);

    /**
     * 核验签到的条件更新：只命中 REGISTERED。
     * 影响 1 行的是本次扫码的成功者，影响 0 行说明已被签到或被取消（文档 11.4.2 第 6 步）。
     */
    int markCheckedIn(@Param("id") Long id);

    // ---------- 供 M11 智能体调用（文档 14.5.4） ----------

    /** 本人有效报名清单，按场次开始时间升序，最多 50 条。 */
    List<AgentRegistrationVO> selectMineForAgent(@Param("userId") Long userId,
                                                 @Param("from") LocalDate from,
                                                 @Param("to") LocalDate to);

    /** 与候选时间段重叠的第一条本人有效报名；没有返回 null。 */
    AgentConflictVO selectOverlap(@Param("userId") Long userId,
                                  @Param("start") LocalDateTime start,
                                  @Param("end") LocalDateTime end);
}
