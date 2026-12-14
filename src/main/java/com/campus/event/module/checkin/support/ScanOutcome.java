package com.campus.event.module.checkin.support;

import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.checkin.vo.CheckinScanVO;

/**
 * 扫码核验的返回三元组：业务码 + 文案 + 数据。
 * <p>
 * **为什么不用抛异常表达核验失败**：文档 11.4.1 明确要求「核验失败也返回 HTTP 200，
 * 用 code 与 data.result 双重表达」，而且失败时 data 里必须有 result（前端靠它决定
 * 绿/黄/红卡片与提示音）。全局异常处理只会产出 {@code data = null}，满足不了这个要求，
 * 所以这里把「失败的结论」当成正常返回值，而不是异常。
 * <p>
 * 真正该抛异常的只有「不该发生」的情况：没权限（20003）、参数非法（10001）、数据库故障。
 */
public record ScanOutcome(int code, String message, CheckinScanVO data) {

    public static final int SUCCESS_CODE = 0;

    public static ScanOutcome success(String message, CheckinScanVO data) {
        return new ScanOutcome(SUCCESS_CODE, message, data);
    }

    public static ScanOutcome fail(ErrorCode errorCode, String message, CheckinScanVO data) {
        return new ScanOutcome(errorCode.getCode(), message, data);
    }

    public boolean success() {
        return code == SUCCESS_CODE;
    }
}
