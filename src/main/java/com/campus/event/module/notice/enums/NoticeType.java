package com.campus.event.module.notice.enums;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import lombok.Getter;

/**
 * 通知类型（文档附录 C：notice.type）。
 * <p>
 * 前端按 name() 做映射表；不接受数字编码（文档 3.7 数据格式约定）。
 * <p>
 * <b>与文档的一处偏差</b>：附录 C 只列了四种，这里多了 {@link #ORDER_EXPIRED}。
 * 原因：M7 的超时关单会把用户已经「占住」的票释放掉，只静默改状态的话，
 * 用户回来只看到一条失效订单而没有任何解释。补一个类型是**新增取值**，
 * 对既有四种的语义与存量数据零影响，前端映射表补一行即可。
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
    REFUND("退款"),
    /** M7 定时任务：订单超时未支付被关闭 */
    ORDER_EXPIRED("订单超时");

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
