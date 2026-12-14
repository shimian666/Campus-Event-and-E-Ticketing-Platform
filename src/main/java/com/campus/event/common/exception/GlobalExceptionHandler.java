package com.campus.event.common.exception;

import com.campus.event.common.result.Result;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

/**
 * 全局异常出口，把各类异常收敛成统一响应外壳。
 *
 * <p>HTTP 状态码口径见文档 3.2：业务异常一律 HTTP 200 + 非 0 code，
 * 只有 401/403/404/405/500 使用非 200，具体由 ErrorCode.httpStatus 决定。
 *
 * <p>注意：Spring Security 的认证/鉴权异常发生在过滤器链，本类捕获不到，
 * 需要单独写 AuthenticationEntryPoint 与 AccessDeniedHandler（待安全层落地时补齐）。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 业务异常：码、文案、data 全部透传。
     */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Object>> handleBiz(BizException e) {
        log.info("业务异常 code={} message={}", e.getCode(), e.getMessage());
        return ResponseEntity.status(e.getHttpStatus())
                .body(Result.fail(e.getErrorCode(), e.getMessage(), e.getData()));
    }

    /**
     * 请求体 @Valid 校验失败：10001，data 为字段级错误列表。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<List<FieldViolation>>> handleBodyInvalid(MethodArgumentNotValidException e) {
        return paramInvalid(toViolations(e.getBindingResult().getFieldErrors()));
    }

    /**
     * 查询参数绑定到对象时的校验失败，与上面同码同结构。
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<List<FieldViolation>>> handleBindInvalid(BindException e) {
        return paramInvalid(toViolations(e.getBindingResult().getFieldErrors()));
    }

    /**
     * 方法参数上的 @Validated 校验失败（如 @RequestParam 直接标约束）。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<List<FieldViolation>>> handleConstraintViolation(ConstraintViolationException e) {
        List<FieldViolation> violations = e.getConstraintViolations().stream()
                .map(this::toViolation)
                .toList();
        return paramInvalid(violations);
    }

    /**
     * 请求体不是合法 JSON、类型对不上：归入参数校验失败。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleNotReadable(HttpMessageNotReadableException e) {
        log.info("请求体解析失败：{}", e.getMessage());
        return body(ErrorCode.PARAM_INVALID);
    }

    /**
     * 缺少必填查询参数。
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<Void>> handleMissingParam(MissingServletRequestParameterException e) {
        return body(ErrorCode.PARAM_INVALID);
    }

    /**
     * 上传超过 multipart 上限。这一条抛在进入 Controller 之前（容器解析多部分表单时），
     * 不接住就会落到 90001，前端只能提示「服务器开小差」，看不出是文件太大。
     * 文档 TC-59 要求明确说明原因。
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleUploadTooLarge(MaxUploadSizeExceededException e) {
        log.info("上传文件超过限制：{}", e.getMessage());
        return ResponseEntity.status(ErrorCode.PARAM_INVALID.getHttpStatus())
                .body(Result.fail(ErrorCode.PARAM_INVALID, "文件超过 5MB，请压缩后再试"));
    }

    /**
     * 多部分请求缺少文件字段（表单里没有 file 这一项）。
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Result<Void>> handleMissingPart(MissingServletRequestPartException e) {
        return ResponseEntity.status(ErrorCode.PARAM_INVALID.getHttpStatus())
                .body(Result.fail(ErrorCode.PARAM_INVALID, "缺少必填的表单字段：" + e.getRequestPartName()));
    }

    /**
     * 路径变量或查询参数类型转换失败，如把 abc 传给 Long 型 id。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.info("参数类型不匹配 name={} value={}", e.getName(), e.getValue());
        return body(ErrorCode.PARAM_INVALID);
    }

    /**
     * 用错 HTTP 动词：405。
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return body(ErrorCode.METHOD_NOT_ALLOWED);
    }

    /**
     * 路径不存在：404。Spring 6.1 起静态资源未命中抛 NoResourceFoundException，老路径抛 NoHandlerFoundException。
     */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<Result<Void>> handleNotFound(Exception e) {
        return body(ErrorCode.RESOURCE_NOT_FOUND);
    }

    /**
     * 数据库异常兜底：500。唯一键冲突若属幂等场景，应在 Service 捕获后返回首次结果，
     * 走到这里说明是未预期的数据问题。
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Result<Void>> handleDataAccess(DataAccessException e) {
        log.error("数据库异常", e);
        return body(ErrorCode.DB_ERROR);
    }

    /**
     * 未预期异常兜底：500。堆栈只进日志，响应不带堆栈。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpected(Exception e) {
        log.error("未捕获异常", e);
        return body(ErrorCode.INTERNAL_ERROR);
    }

    private ResponseEntity<Result<List<FieldViolation>>> paramInvalid(List<FieldViolation> violations) {
        return ResponseEntity.status(ErrorCode.PARAM_INVALID.getHttpStatus())
                .body(Result.fail(ErrorCode.PARAM_INVALID, ErrorCode.PARAM_INVALID.getMessage(), violations));
    }

    private ResponseEntity<Result<Void>> body(ErrorCode errorCode) {
        return ResponseEntity.status(errorCode.getHttpStatus())
                .body(Result.fail(errorCode));
    }

    private List<FieldViolation> toViolations(List<FieldError> fieldErrors) {
        return fieldErrors.stream()
                .map(fe -> new FieldViolation(fe.getField(), fe.getDefaultMessage()))
                .toList();
    }

    private FieldViolation toViolation(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath() == null ? "" : violation.getPropertyPath().toString();
        String field = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : path;
        return new FieldViolation(field, violation.getMessage());
    }
}
