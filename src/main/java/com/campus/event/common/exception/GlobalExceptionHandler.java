package com.campus.event.common.exception;

import com.campus.event.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 全局异常处理（文档 3.2 / 16.7）：所有业务异常一律 HTTP 200 + 非 0 code，
 * 只有容器级错误（401/403/404/405/500）才用非 200 状态码。
 * <p>
 * 注意顺序：BizException 必须排在 Exception 之前，否则会被兜底分支吃掉。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public Result<Void> handleBiz(BizException e) {
        log.warn("业务异常 code={} message={}", e.getCode(), e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    /**
     * 带 payload 的业务异常（如 60002 重复下单要回已有订单的 id 与过期时间）。
     * <p>
     * 必须单独声明：本类是 {@link BizException} 的子类，Spring 按「最具体类型优先」匹配，
     * 有这一条才会走这里；否则 data 会被 {@link #handleBiz} 丢掉。
     */
    @ExceptionHandler(BizDataException.class)
    public Result<Object> handleBizData(BizDataException e) {
        log.warn("业务异常(带数据) code={} message={}", e.getCode(), e.getMessage());
        return Result.fail(e.getCode(), e.getMessage(), e.getData());
    }

    /**
     * DTO 校验失败：data 返回字段级错误列表 [{field, message}]（文档 3.2.1）。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<List<Map<String, String>>> handleInvalid(MethodArgumentNotValidException e) {
        List<Map<String, String>> errors = new ArrayList<>();
        for (FieldError fieldError : e.getBindingResult().getFieldErrors()) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("field", fieldError.getField());
            item.put("message", fieldError.getDefaultMessage());
            errors.add(item);
        }
        log.warn("参数校验失败 fields={}", errors);
        return Result.fail(ErrorCode.PARAM_INVALID.getCode(), ErrorCode.PARAM_INVALID.getMessage(), errors);
    }

    /**
     * 数据库异常：单独映射成 90002，避免和「没写对的空指针」混成同一个码，
     * 排查时一眼能看出是 SQL / 约束问题（文档 3.6）。
     */
    @ExceptionHandler(DataAccessException.class)
    public Result<Void> handleDataAccess(DataAccessException e) {
        log.error("数据库异常", e);
        return Result.fail(ErrorCode.DB_ERROR.getCode(), ErrorCode.DB_ERROR.getMessage());
    }

    /**
     * 兜底：日志留堆栈，响应不带堆栈（文档 3.6 90001）。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleUnexpected(Exception e) {
        log.error("未捕获异常", e);
        return Result.fail(ErrorCode.INTERNAL_ERROR.getCode(), ErrorCode.INTERNAL_ERROR.getMessage());
    }
}
