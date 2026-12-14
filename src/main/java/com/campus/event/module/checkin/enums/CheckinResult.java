package com.campus.event.module.checkin.enums;

/**
 * 核验结果（文档 11.6：check_in_record.result 的取值域）。
 * <p>
 * 五个值只有 SUCCESS 表示「入场成功」，其余四个都是**失败但照样写记录**的结论——
 * 现场纠纷要能追溯「谁在几点拿什么码来扫过」，所以失败也必须落库。
 * <p>
 * 注意 INVALID 同时覆盖「票码查不到」（70001）与「票已取消/已退」（70005）两种业务码：
 * 库里只存业务语义，具体错误码由 Service 现场决定，不要为了对齐错误码把枚举拆成六个，
 * 否则 result 列的含义就跟着错误码表漂移了。
 */
public enum CheckinResult {

    /** 核验通过，报名置 CHECKED_IN */
    SUCCESS,

    /** 该票本次或此前已被核验（含并发抢跑） */
    DUPLICATE,

    /** 票码无效，或票已取消/退票 */
    INVALID,

    /** 不在入场时间窗（早于开场前 N 分钟，或晚于场次结束） */
    EXPIRED,

    /** 票不属于当前检票口的场次 */
    WRONG_SESSION;

    /** 严格解析：查询参数写错要报 10001，不能静默当成「不筛选」 */
    public static CheckinResult fromCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        for (CheckinResult value : values()) {
            if (value.name().equalsIgnoreCase(code.trim())) {
                return value;
            }
        }
        return null;
    }
}
