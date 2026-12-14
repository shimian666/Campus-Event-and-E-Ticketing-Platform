package com.campus.event.module.checkin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.module.checkin.entity.CheckinRecord;
import com.campus.event.module.checkin.enums.CheckinResult;
import com.campus.event.module.checkin.vo.CheckinEventBriefVO;
import com.campus.event.module.checkin.vo.CheckinExportRowVO;
import com.campus.event.module.checkin.vo.CheckinRecordItemVO;
import com.campus.event.module.checkin.vo.CheckinSessionStatVO;
import com.campus.event.module.checkin.vo.CheckinStatisticsVO;
import com.campus.event.module.checkin.vo.CheckinTicketTypeStatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * M8 核验记录的读写入口。
 *
 * <p>写只有一种：插入一条核验记录，成功与失败都写（文档 11.1「失败也记录」）。
 * 读有三类：记录分页、到场统计、签到名单导出，全部用 SQL 聚合，不查明细回 Java 循环。
 *
 * <p>registration 的读取与状态更新不在这里：那是 M6 的表，
 * 由 {@code RegistrationService} 提供快照与条件更新（文档 2.6 的模块依赖方向）。
 */
@Mapper
public interface CheckinRecordMapper extends BaseMapper<CheckinRecord> {

    /** 审计与统计前的归属校验来源，查不到返回 null。 */
    CheckinEventBriefVO selectEventBrief(@Param("eventId") Long eventId);

    /**
     * 核验记录分页（文档 11.3 第 2 条）。失败记录的 registration_id 为 NULL，
     * 因此持票人用 LEFT JOIN 取，取不到就是空。
     *
     * @param organizerId 非空时只返回该组织者名下活动的记录，CHECKER / ADMIN 传 null 看全部
     */
    IPage<CheckinRecordItemVO> selectRecordPage(IPage<?> page,
                                                @Param("eventId") Long eventId,
                                                @Param("sessionId") Long sessionId,
                                                @Param("result") CheckinResult result,
                                                @Param("organizerId") Long organizerId);

    /** 到场统计的汇总段（文档 11.4.3）。 */
    CheckinStatisticsVO selectOverview(@Param("eventId") Long eventId,
                                       @Param("sessionId") Long sessionId);

    /** 到场统计的场次分布，LEFT JOIN 保证没人报名的场次也出现在列表里。 */
    List<CheckinSessionStatVO> selectSessionStats(@Param("eventId") Long eventId,
                                                  @Param("sessionId") Long sessionId);

    /** 到场统计的票种分布。 */
    List<CheckinTicketTypeStatVO> selectTicketTypeStats(@Param("eventId") Long eventId,
                                                        @Param("sessionId") Long sessionId);

    /** 签到名单导出（文档 11.2「名单导出」），含状态列，取消与退票的记录也能对上账。 */
    List<CheckinExportRowVO> selectExportRows(@Param("eventId") Long eventId,
                                              @Param("sessionId") Long sessionId);
}
