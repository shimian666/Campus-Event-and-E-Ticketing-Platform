package com.campus.event.module.registration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.registration.dto.CheckinRecordBriefRow;
import com.campus.event.module.registration.dto.EventRegistrationRow;
import com.campus.event.module.registration.dto.RegistrationRow;
import com.campus.event.module.registration.dto.RegistrationSaleRow;
import com.campus.event.module.registration.dto.TicketHolderRow;
import com.campus.event.module.registration.entity.Registration;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 报名读写（SQL 见 resources/mapper/registration/RegistrationMapper.xml）。
 * <p>
 * <b>表归属</b>：本 Mapper 只写 registration 一张表。库存（ticket_type）与名额（event_session）
 * 的原子 UPDATE 也放在这里，是「M4/M5 尚未进库」阶段的临时落点——与 {@code OrderMapper}
 * 里的四条同源语句一致，M5 落地后统一收敛成对 {@code TicketService / SessionService} 的调用，
 * 届时只删这里的两组方法，Service 代码不动。
 * <p>
 * <b>只读联查</b>：event_info / event_session / ticket_type / sys_user / check_in_record 都是
 * 只读投影。check_in_record 属于 M8，之所以不调 CheckinService，是因为 M8 已经依赖 M6，
 * 反向调用会形成构造器循环依赖（Spring 启动直接失败），只读联查是文档 2.4.3 允许的一侧。
 */
@Mapper
public interface RegistrationMapper extends BaseMapper<Registration> {

    // ==================================================================
    // 读：票夹 / 详情
    // ==================================================================

    /**
     * 我的票夹分页。
     *
     * @param scope upcoming（start_time &gt; now）/ past（start_time &lt;= now）/ all
     */
    List<RegistrationRow> selectMyPage(@Param("userId") Long userId,
                                       @Param("status") String status,
                                       @Param("scope") String scope,
                                       @Param("now") LocalDateTime now,
                                       @Param("offset") int offset,
                                       @Param("size") int size);

    /** 与 selectMyPage 共用同一套过滤条件，保证 total 与 records 不会对不上 */
    long countMy(@Param("userId") Long userId,
                 @Param("status") String status,
                 @Param("scope") String scope,
                 @Param("now") LocalDateTime now);

    /**
     * 单条详情：比票夹多带 organizer_id（ORGANIZER 归属校验）、
     * event_info.notice（参与须知）与 sys_user 的 real_name/student_no（票面脱敏展示）。
     *
     * @return 不存在或 deleted=1 时返回 null
     */
    RegistrationRow selectDetailById(@Param("id") Long id);

    /**
     * 当日已生成的报名数，用于推算 registration_no 的日内序号（文档 9.4.6）。
     * <p>
     * 只做计数、不取 max：单号可能被历史数据「跳号」，但序号只要保证唯一即可
     * （唯一性最终由 uk_reg_no 兜底，撞号时 Service 换号重试）。
     *
     * @param prefix 形如 {@code R20261213}
     */
    long countByDayPrefix(@Param("prefix") String prefix);

    // ==================================================================
    // 读：提交报名前置
    // ==================================================================

    /** 幂等预检（文档 9.5 第 4 步）：命中则直接返回首次结果，不再扣库存 */
    Registration selectByIdempotencyKey(@Param("key") String key);

    /**
     * 前置查重：该用户在该场次是否已有有效报名（REGISTERED / CHECKED_IN）。
     * <p>
     * 这只是「给出可读的 50001」的优化，不是并发防线——真正的防线是
     * {@code uk_reg_user_active_session}，两个并发请求会同时查到 null 然后各插一条，
     * 由唯一键挡住其中一个。
     */
    Long selectActiveRegistrationId(@Param("userId") Long userId,
                                    @Param("sessionId") Long sessionId);

    /**
     * 提交报名的一次性取数：场次 + 活动 + 票种三表 JOIN。
     * <p>
     * 票种用 LEFT JOIN：票种 id 传错时要能区分「场次不存在（30005）」与「票种不存在（40001）」，
     * 用 INNER JOIN 会让两种情况都返回 null，前端提示就说不清是哪一步错了。
     */
    RegistrationSaleRow selectSaleRow(@Param("sessionId") Long sessionId,
                                      @Param("ticketTypeId") Long ticketTypeId);

    /** 持票人档案（实名票校验用），不存在返回 null */
    TicketHolderRow selectHolder(@Param("userId") Long userId);

    // ==================================================================
    // 写：库存与名额（原子语句，与 OrderMapper 同源）
    // ==================================================================

    /** @return 1 = 扣减成功；0 = 已售罄（40002） */
    int decreaseStock(@Param("ticketId") Long ticketId);

    /** @return 1 = 回补成功；0 = 已回补到 total_stock（计数异常，由调用方记录） */
    int increaseStock(@Param("ticketId") Long ticketId);

    /** @return 1 = 占位成功；0 = 名额已满或场次被并发关闭（30007） */
    int increaseBooked(@Param("sessionId") Long sessionId);

    /** @return 1 = 回补成功；0 = booked 已为 0（计数异常，由调用方记录） */
    int decreaseBooked(@Param("sessionId") Long sessionId);

    // ==================================================================
    // 写：状态流转
    // ==================================================================

    /**
     * M8 核验的条件更新（文档 11.4.2 的 SQL）：只有 status 仍是 REGISTERED 才改成 CHECKED_IN。
     *
     * @return 影响行数：1 = 本次签到成功；0 = 已被并发签到（调用方按 DUPLICATE 处理）
     */
    int markCheckedIn(@Param("id") Long id, @Param("checkInTime") LocalDateTime checkInTime);

    /**
     * M7 退款的条件更新（文档 10.4.5）：只有 status 仍是 REGISTERED 才改成 REFUNDED。
     *
     * @return 影响行数：1 = 退票成功；0 = 已签到 / 已退 / 记录不存在（调用方回滚退款）
     */
    int markRefunded(@Param("id") Long id, @Param("cancelledAt") LocalDateTime cancelledAt);

    /**
     * 用户主动取消报名的条件更新（文档 9.6）。
     * <p>
     * {@code user_id} 条件是可选的：本人取消时传当前用户 id（越权尝试影响 0 行）；
     * ADMIN 代取消时传 null（{@code <if>} 不拼该条件）。把「谁能取消」放在 Service 的归属校验里，
     * SQL 只负责「状态必须还是 REGISTERED」这一条并发防线。
     *
     * @return 影响行数：1 = 取消成功；0 = 状态已变（已签到/已取消）或不属于该用户
     */
    int markCancelled(@Param("id") Long id,
                      @Param("userId") Long userId,
                      @Param("cancelledAt") LocalDateTime cancelledAt);

    // ==================================================================
    // 读：活动报名名单
    // ==================================================================

    /** 活动归属校验：活动不存在或已删除返回 null */
    Long selectEventOrganizerId(@Param("eventId") Long eventId);

    List<EventRegistrationRow> selectEventPage(@Param("eventId") Long eventId,
                                               @Param("sessionId") Long sessionId,
                                               @Param("status") String status,
                                               @Param("keyword") String keyword,
                                               @Param("offset") int offset,
                                               @Param("size") int size);

    long countEvent(@Param("eventId") Long eventId,
                    @Param("sessionId") Long sessionId,
                    @Param("status") String status,
                    @Param("keyword") String keyword);

    // ==================================================================
    // 读：单票核验记录 / 关联订单
    // ==================================================================

    /**
     * 该票的全部核验记录，按时间倒序。
     * <p>
     * <b>按 ticket_code 而不是 registration_id 查</b>：M8 为了「一次成功签到只留一条记录」
     * 把失败记录的 registration_id 一律置 NULL（否则会撞 uk_checkin_registration），
     * 所以按 registration_id 只能查到成功那一条，「这张票被扫了几次、失败几次」就永远看不到。
     * ticket_code 在失败记录里也是必填的，按它查才是完整的扫描轨迹。
     */
    List<CheckinRecordBriefRow> selectCheckinRecords(@Param("ticketCode") String ticketCode);

    /**
     * 付费票取消时，把「请走退票」的订单 id 带回去（文档 9.4.6 的 data.orderId）。
     * <p>
     * 只读联查 ticket_order：M6 不写这张表（那是 M7 的职责），但要让用户知道该点哪个按钮。
     * 找不到订单返回 null（付费票却没有订单 = 脏数据），此时仍返回 50004，只是不带 orderId。
     */
    Long selectOrderIdByRegistration(@Param("registrationId") Long registrationId);
}
