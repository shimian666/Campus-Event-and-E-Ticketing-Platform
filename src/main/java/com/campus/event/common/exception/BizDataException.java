package com.campus.event.common.exception;

/**
 * 携带 data 的业务异常。
 * <p>
 * 绝大多数业务失败只需要 code + message，用 {@link BizException} 就够。但有一类例外：
 * 文档 10.4.1 的「重复下单」要求返回 {@code code=60002} 的同时把已有订单的
 * {@code orderId} 与 {@code expireTime} 一起给前端——前端要拿这两个值直接跳转到
 * 「继续支付」页面。若只返回 code，用户看到「你有一笔待支付订单」却点不进去。
 * <p>
 * 为什么不让 {@link BizException} 直接带 data：那个类被全项目 90+ 处使用，
 * 加一个可变字段等于给了「随手塞数据进异常」的口子，错误响应会慢慢变成第二个返回值通道。
 * 单独建一个子类，语义明确：**只有确实需要 payload 的失败才用它**。
 * <p>
 * 捕获顺序由 Spring 的「最具体类型优先」保证：本类有独立 handler，
 * 不会被 {@code handleBiz} 抢走。
 */
public class BizDataException extends BizException {

    /** 随错误一起下发的业务数据，允许为 null */
    private final transient Object data;

    public BizDataException(ErrorCode errorCode, Object data) {
        super(errorCode);
        this.data = data;
    }

    public BizDataException(ErrorCode errorCode, String message, Object data) {
        super(errorCode, message);
        this.data = data;
    }

    public Object getData() {
        return data;
    }
}
