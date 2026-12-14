package com.campus.event.common.exception;

/**
 * 业务异常。Service 层校验失败时抛它，由 GlobalExceptionHandler 统一包装成 Result。
 *
 * <p>刻意继承 RuntimeException：项目里的事务注解统一写 @Transactional(rollbackFor = Exception.class)，
 * 用受检异常一旦漏写 rollbackFor 就会静默不回滚。
 *
 * <p>只携带错误码、文案与可选数据，禁止把 Entity 塞进 data（跨层不传 Entity）。
 */
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient Object data;

    /**
     * 用枚举自带的固定文案，最常见。
     */
    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.data = null;
    }

    /**
     * 固定码 + 动态文案。适用于需要把细节告诉用户的场景，如「该票种已售罄，当前仅剩 8 张」。
     */
    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.data = null;
    }

    private BizException(ErrorCode errorCode, String message, Object data) {
        super(message);
        this.errorCode = errorCode;
        this.data = data;
    }

    /**
     * 固定码 + 附加数据。适用于 data 要回带上下文的场景，如冲突的场次、字段错误列表。
     * 用静态工厂而不是重载构造器，避免 (ErrorCode, String) 与 (ErrorCode, Object) 的语义歧义。
     */
    public static BizException withData(ErrorCode errorCode, Object data) {
        return new BizException(errorCode, errorCode.getMessage(), data);
    }

    /**
     * 固定码 + 动态文案 + 附加数据。
     * 用于「码要对、文案要按场景改写、data 还要回带上下文」的三件事同时成立的场景，
     * 如「你有一笔待支付订单，请先完成或取消」+ 已有订单 id 与 expireTime。
     */
    public static BizException withData(ErrorCode errorCode, String message, Object data) {
        return new BizException(errorCode, message, data);
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public int getCode() {
        return errorCode.getCode();
    }

    public int getHttpStatus() {
        return errorCode.getHttpStatus();
    }

    public Object getData() {
        return data;
    }
}
