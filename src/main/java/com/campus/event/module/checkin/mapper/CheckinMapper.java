package com.campus.event.module.checkin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.checkin.dto.CheckinExportRow;
import com.campus.event.module.checkin.dto.CheckinRecordRow;
import com.campus.event.module.checkin.dto.CheckinTicketRow;
import com.campus.event.module.checkin.dto.EventStatRow;
import com.campus.event.module.checkin.dto.SessionStatRow;
import com.campus.event.module.checkin.dto.TicketTypeStatRow;
import com.campus.event.module.checkin.entity.CheckInRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * M8 核验（SQL 见 resources/mapper/checkin/CheckinMapper.xml）。
 * <p>
 * 本 Mapper 只写 **check_in_record** 一张表；报名状态的改动走
 * {@code RegistrationService.markCheckedIn()}（表的写入方仍是 M6，文档 2.4.3「写只走对方 Service」）。
 * <p>
 * 其余表（registration / event_info / event_session / ticket_type / sys_user）在这里一律**只读联查**：
 * 统计与名单导出靠在 SQL 里聚合，绝不在 Java 里 for 循环累加（文档 13.1 的硬规定，
 * 分页场景下内存聚合会只统计当前页，直接算错）。
 */
@Mapper
public interface CheckinMapper extends BaseMapper<CheckInRecord> {

    /**
     * 按票码查报名（走 uk_reg_ticket_code）。
     * 一次带出判定五步所需的全部字段，避免判定过程中二次查库放大并发窗口。
     *
     * @return 查不到或 deleted=1 返回 null → 记 INVALID 并写一条 registration_id 为 NULL 的记录
     */
    CheckinTicketRow selectByTicketCode(@Param("ticketCode") String ticketCode);

    /** 手动补签按报名 id 查，字段集合与 selectByTicketCode 完全一致 */
    CheckinTicketRow selectByRegistrationId(@Param("registrationId") Long registrationId);

    /**
     * 该报名第一次成功核验的时间。
     * <p>
     * 用 check_in_record 而不是 registration.check_in_time：状态被人工改回 REGISTERED 时，
     * 唯一键仍然占着，只有记录表能说出真实的首扫时间。
     */
    LocalDateTime selectFirstSuccessTime(@Param("registrationId") Long registrationId);

    /** 插入一条核验记录（成功/失败都走这里；失败时 registrationId 传 null） */
    int insertRecord(CheckInRecord record);

    List<CheckinRecordRow> selectRecordPage(@Param("eventId") Long eventId,
                                            @Param("sessionId") Long sessionId,
                                            @Param("result") String result,
                                            @Param("organizerId") Long organizerId,
                                            @Param("offset") int offset,
                                            @Param("size") int size);

    long countRecords(@Param("eventId") Long eventId,
                      @Param("sessionId") Long sessionId,
                      @Param("result") String result,
                      @Param("organizerId") Long organizerId);

    /** 活动级聚合；活动不存在返回 null，报名为 0 返回一行全 0 */
    EventStatRow selectEventStat(@Param("eventId") Long eventId);

    List<SessionStatRow> selectSessionStats(@Param("eventId") Long eventId);

    List<TicketTypeStatRow> selectTicketTypeStats(@Param("eventId") Long eventId);

    /** 按场次查活动 id（统计接口允许只传 sessionId） */
    Long selectEventIdBySession(@Param("sessionId") Long sessionId);

    /**
     * 该场次所属活动的组织者 id；场次不存在/已删除返回 null。
     * <p>
     * ORGANIZER 的核验权限按「检票口场次的归属」判定，而不是按「票的归属」：
     * 核验员站在第一场检票口，就只该动第一场所在活动的票；
     * 拿别人的票来扫，要走的是 WRONG_SESSION 分支而不是 20003。
     */
    Long selectSessionOrganizerId(@Param("sessionId") Long sessionId);

    /** 签到名单导出：全量、含已取消与已退票 */
    List<CheckinExportRow> selectExportRows(@Param("eventId") Long eventId);

    /**
     * 写操作审计（audit_log 是横切表，不属于任何业务模块）。
     * M10 落地 AuditService 后，这里收敛成对它的调用，SQL 本身不重复写。
     */
    int insertAuditLog(@Param("operatorId") Long operatorId,
                       @Param("action") String action,
                       @Param("targetType") String targetType,
                       @Param("targetId") Long targetId,
                       @Param("detail") String detail);
}
