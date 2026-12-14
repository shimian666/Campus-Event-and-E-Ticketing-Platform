package com.campus.event.common.result;

import com.campus.event.common.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

/**
 * 统一响应外壳：code / message / data 三个字段，前端拦截器只判断 code。
 * code = 0 表示成功，非 0 见错误码表。
 */
@Schema(description = "统一响应外壳：code 为 0 表示成功，非 0 见错误码表")
@Getter
public class Result<T> {

    public static final int SUCCESS_CODE = 0;
    public static final String SUCCESS_MESSAGE = "OK";

    @Schema(description = "业务状态码，0 表示成功", example = "0")
    private final int code;

    @Schema(description = "响应提示文案，成功时为 OK，失败时为具体错误原因", example = "OK")
    private final String message;

    @Schema(description = "业务数据，失败时可能为 null")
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

    /**
     * 成功但带业务文案，如「登录成功」「注册成功」。
     * 前端拦截器只判断 code，message 仅用于直接展示给用户的场景。
     */
    public static <T> Result<T> ok(T data, String message) {
        return new Result<>(SUCCESS_CODE, message, data);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    public static <T> Result<T> fail(int code, String message, T data) {
        return new Result<>(code, message, data);
    }

    /**
     * 失败：码与文案都取枚举，Service 与 Controller 不再手写字符串。
     */
    public static <T> Result<T> fail(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getMessage(), null);
    }

    /**
     * 失败：固定码 + 动态文案，如「该票种已售罄，当前仅剩 8 张」。
     */
    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return new Result<>(errorCode.getCode(), message, null);
    }

    /**
     * 失败：固定码 + 动态文案 + data，用于 10001 回带字段错误列表等场景。
     */
    public static <T> Result<T> fail(ErrorCode errorCode, String message, T data) {
        return new Result<>(errorCode.getCode(), message, data);
    }

    /**
     * 供服务端判断用，不参与序列化：响应体只允许 code / message / data 三个字段（文档 3.2）。
     */
    @JsonIgnore
    public boolean isSuccess() {
        return code == SUCCESS_CODE;
    }
}
