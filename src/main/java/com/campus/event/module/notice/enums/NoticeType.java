package com.campus.event.module.notice.enums;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import lombok.Getter;

/**
 * 通知类型（文档附录 C：notice.type）。
 * <p>
 * 只允许这四种，前端做映射表；不接受数字编码（文档 3.7 数据格式约定）。
 */
@Getter
public enum NoticeType {

    /** 报名成功或支付成功生成报名 */
    REGISTER_SUCCESS("报名成功"),
    /** 活动取消、场次改期、时间变更 */
    EVENT_CHANGED("活动变更"),
    /** 定时任务：开场前 24 小时 */
    EVENT_REMINDER("开场提醒"),
    /** 退款完成 */
    REFUND("退款");

    private final String label;

    NoticeType(String label) {
        this.label = label;
    }

    /**
     * 严格解析：非法值直接抛 10001，不做「猜一个最像的」这种兜底。
     */
    public static NoticeType fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "通知类型不能为空");
        }
        for (NoticeType type : values()) {
            if (type.name().equalsIgnoreCase(code.trim())) {
                return type;
            }
        }
        throw new BizException(ErrorCode.PARAM_INVALID, "通知类型不合法：" + code);
    }
}
