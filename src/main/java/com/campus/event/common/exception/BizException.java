package com.campus.event.common.exception;

import lombok.Getter;

/**
 * 业务异常：携带错误码，由 GlobalExceptionHandler 统一包装成 Result。
 * <p>
 * 约定：Service 层只抛这个异常，不抛 RuntimeException 裸奔，也不在 Controller 里拼错误码。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }

    /**
     * 覆盖默认文案。文案必须能直接展示给用户（文档 3.2：message 面向用户，可直接放进 ElMessage）。
     */
    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }
}
