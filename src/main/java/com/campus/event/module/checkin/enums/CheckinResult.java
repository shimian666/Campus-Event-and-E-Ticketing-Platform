package com.campus.event.module.checkin.enums;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;

/**
 * 核验结果码，对应 schema.sql 的 {@code check_in_record.result}（文档 11.1、11.4.2）。
 *
 * <p>五种结果与错误码的对应关系固定，不能互换：
 * <ul>
 *   <li>SUCCESS → code=0；</li>
 *   <li>DUPLICATE → 70002；</li>
 *   <li>INVALID → 70001（票码查不到）或 70005（票已取消 / 已退）；</li>
 *   <li>WRONG_SESSION → 70003；</li>
 *   <li>EXPIRED → 70004（不在入场时间窗）。</li>
 * </ul>
 * 失败的三种情况共用 INVALID 这个 result，是为了让前端只按 result 渲染三种颜色（绿 / 黄 / 红），
 * 具体原因读 message 与 code。
 */
public enum CheckinResult {

    /** 核验成功，报名已置为 CHECKED_IN */
    SUCCESS,

    /** 重复核验：该票本次之前已经入场 */
    DUPLICATE,

    /** 无效票：票码不存在，或票已取消 / 已退 */
    INVALID,

    /** 不在入场时间窗：太早或场次已结束 */
    EXPIRED,

    /** 场次不符：票属于另一场 */
    WRONG_SESSION;

    /**
     * 解析查询参数里的 result 过滤值，非法值报 10001 而不是静默返回空列表。
     */
    public static CheckinResult parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        for (CheckinResult result : values()) {
            if (result.name().equalsIgnoreCase(raw.trim())) {
                return result;
            }
        }
        throw new BizException(ErrorCode.PARAM_INVALID,
                "result 只能是 SUCCESS、DUPLICATE、INVALID、EXPIRED 或 WRONG_SESSION");
    }
}
