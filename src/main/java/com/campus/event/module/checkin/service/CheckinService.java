package com.campus.event.module.checkin.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.checkin.dto.CheckinRecordQueryReq;
import com.campus.event.module.checkin.dto.CheckinScanReq;
import com.campus.event.module.checkin.dto.ManualCheckinReq;
import com.campus.event.module.checkin.support.ScanOutcome;
import com.campus.event.module.checkin.vo.CheckinRecordVO;
import com.campus.event.module.checkin.vo.CheckinStatisticsVO;

/**
 * M8 现场核验（文档第 11 章）。
 * <p>
 * 五个接口一一对应：扫码、记录、统计、导出、补签。
 * 与 M6/M9 的差别在于**返回值形态**：扫码的「失败」是业务结论而不是异常，
 * 所以用 {@link ScanOutcome} 带回 code/message/data，不抛 BizException（文档 11.4.1）。
 */
public interface CheckinService {

    /**
     * 扫码核验（文档 11.4.2 的八步判定）。
     * <p>
     * 无论成功失败都写一条 check_in_record；失败记录的 registration_id 为 NULL。
     *
     * @param checkerId 当前操作人（写入 checker_id）
     * @param role      当前角色：CHECKER / ORGANIZER（限本人活动）/ ADMIN
     */
    ScanOutcome scan(Long checkerId, String role, CheckinScanReq req);

    /** 核验记录分页：ORGANIZER 只能看到自己活动的记录（在 SQL 里强制收窄） */
    PageResult<CheckinRecordVO> records(Long userId, String role, CheckinRecordQueryReq req);

    /** 到场统计：eventId 与 sessionId 至少给一个，全部由 SQL 聚合 */
    CheckinStatisticsVO statistics(Long userId, String role, Long eventId, Long sessionId);

    /** 签到名单 CSV（带 BOM，含已取消与已退票） */
    byte[] exportCsv(Long userId, String role, Long eventId);

    /** 手动补签：跳过时间窗与场次校验，但必须留审计 */
    ScanOutcome manual(Long userId, String role, ManualCheckinReq req);
}
