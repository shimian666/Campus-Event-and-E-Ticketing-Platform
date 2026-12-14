package com.campus.event.module.checkin.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.checkin.dto.CheckinRecordQuery;
import com.campus.event.module.checkin.dto.CheckinScanRequest;
import com.campus.event.module.checkin.dto.ManualCheckinRequest;
import com.campus.event.module.checkin.vo.CheckinExportRowVO;
import com.campus.event.module.checkin.vo.CheckinRecordItemVO;
import com.campus.event.module.checkin.vo.CheckinScanVO;
import com.campus.event.module.checkin.vo.CheckinStatisticsVO;
import com.campus.event.module.checkin.vo.ManualCheckinVO;

import java.util.List;

/**
 * M8 现场核验服务，对应需求文档第 11 章。
 *
 * <p>契约：
 * <ul>
 *   <li>{@link #scan} 的判定顺序固定为文档 11.4.2 的 1—8 步，换序会改变语义
 *       （先判重复再判场次，会把「拿错场次的票」误报成「重复签到」）；</li>
 *   <li>每一次扫码无论成败都写一条 check_in_record；失败记录的 registration_id 恒为 NULL；</li>
 *   <li>报名状态的流转走 M6 的条件更新，本模块不直接写 registration 表。</li>
 * </ul>
 */
public interface CheckinService {

    /**
     * 扫码核验（文档 11.4.1）。
     *
     * <p>成功返回 SUCCESS；失败抛 {@link com.campus.event.common.exception.BizException}，
     * data 里仍是同结构的 {@link CheckinScanVO}（含 result），前端按 result 渲染颜色、按 message 显示文案。
     *
     * @throws com.campus.event.common.exception.BizException
     *         70001 / 70002 / 70003 / 70004 / 70005 / 20003 / 10001
     */
    CheckinScanVO scan(CheckinScanRequest request);

    /**
     * 核验记录分页（文档 11.3 第 2 条）。组织者只能看到自己活动的记录，核验员与管理员看全部。
     *
     * @throws com.campus.event.common.exception.BizException 30001 / 20003 / 10001
     */
    PageResult<CheckinRecordItemVO> records(CheckinRecordQuery query);

    /**
     * 到场统计（文档 11.4.3），eventId 必填、sessionId 可空表示整个活动。
     *
     * @throws com.campus.event.common.exception.BizException 30001 / 20003
     */
    CheckinStatisticsVO statistics(Long eventId, Long sessionId);

    /**
     * 签到名单导出（文档 11.2「名单导出」），限组织者本人 / ADMIN，不做脱敏。
     *
     * @throws com.campus.event.common.exception.BizException 30001 / 20003
     */
    List<CheckinExportRowVO> exportRows(Long eventId, Long sessionId);

    /**
     * 手动补签（文档 11.3 第 5 条）：为无法扫码的人人工签到，写核验记录与审计。
     *
     * <p>不校验入场时间窗——补签的场景是「人已经在现场」，用时间窗挡住它没有意义；
     * 但状态校验与扫码一致：已签到返回 70002，已取消 / 已退返回 70005。
     *
     * @throws com.campus.event.common.exception.BizException 50002 / 70002 / 70005 / 20003
     */
    ManualCheckinVO manual(ManualCheckinRequest request);
}
