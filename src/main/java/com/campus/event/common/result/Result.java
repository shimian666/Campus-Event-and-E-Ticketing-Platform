package com.campus.event.common.result;

import lombok.Getter;

/**
 * 统一响应外壳：code / message / data 三个字段，前端拦截器只判断 code。
 * code = 0 表示成功，非 0 见错误码表。
 */
@Getter
public class Result<T> {

    public static final int SUCCESS_CODE = 0;
    public static final String SUCCESS_MESSAGE = "OK";

    private final int code;
    private final String message;
    private final T data;

    private Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> ok() {
        return new Result<>(SUCCESS_CODE, SUCCESS_MESSAGE, null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(SUCCESS_CODE, SUCCESS_MESSAGE, data);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    public static <T> Result<T> fail(int code, String message, T data) {
        return new Result<>(code, message, data);
    }

    /**
     * 业务码与文案都由业务层决定的接口用（如核验扫码：成功时 message 是「核验成功，请入场」，
     * 失败时 code=70002 但 data 里必须带 result）。与 fail 对称，避免在两个分支之间
     * 各写一次构造逻辑。
     */
    public static <T> Result<T> of(int code, String message, T data) {
        return new Result<>(code, message, data);
    }

    public boolean isSuccess() {
        return code == SUCCESS_CODE;
    }
}
