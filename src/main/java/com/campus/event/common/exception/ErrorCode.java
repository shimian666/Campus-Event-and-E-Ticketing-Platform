package com.campus.event.common.exception;

/**
 * 全系统业务错误码，与需求文档 3.6 节错误码总表逐条对应。
 *
 * <p>每个枚举把「码、面向用户的中文文案、HTTP 状态码」绑在一起，Service 抛错时只传枚举，
 * 文案与码不会在两处各写一遍。
 *
 * <p>HTTP 状态码的口径（文档 3.2）：业务异常一律 HTTP 200 + 非 0 code；
 * 只有未认证 401、越权 403、路径不存在 404、方法不支持 405、服务器异常 500 才用非 200。
 * 因此本枚举默认 200，仅认证类与系统类显式指定。
 */
public enum ErrorCode {

    SUCCESS(0, "OK"),

    // ---------- 1xxxx 通用 ----------
    PARAM_INVALID(10001, "参数校验失败"),
    METHOD_NOT_ALLOWED(10002, "请求方法不支持", 405),
    RESOURCE_NOT_FOUND(10003, "数据不存在或已删除", 404),
    DUPLICATE_REQUEST(10004, "重复提交，请勿多次点击"),
    TOO_MANY_REQUESTS(10005, "操作过于频繁，请稍后再试"),
    // 文档 5.4.2 把「场地名称已存在」写成 10003，但 3.6 总表里 10003 是 RESOURCE_NOT_FOUND，
    // 两者冲突。按 3.6 为准新增专用码，语义与 20006 USERNAME_EXISTS 一致。
    VENUE_NAME_EXISTS(10006, "场地名称已存在"),

    // ---------- 2xxxx 认证与用户 ----------
    // 401：令牌缺失/失效/账号禁用，前端据此清空登录态并跳登录页
    UNAUTHORIZED(20001, "未登录或登录已失效", 401),
    TOKEN_EXPIRED(20002, "登录已过期，请重新登录", 401),
    FORBIDDEN(20003, "无权限执行该操作", 403),
    ACCOUNT_DISABLED(20004, "账号已被禁用，请联系管理员", 401),
    // 20005—20008 是登录/注册表单上的业务提示，走 200，避免前端误判为登录态失效
    BAD_CREDENTIALS(20005, "账号或密码错误"),
    USERNAME_EXISTS(20006, "该登录账号已被注册"),
    STUDENT_NO_EXISTS(20007, "该学号已被注册"),
    OLD_PASSWORD_WRONG(20008, "原密码不正确"),

    // ---------- 3xxxx 活动与场次 ----------
    EVENT_NOT_FOUND(30001, "活动不存在"),
    EVENT_STATUS_INVALID(30002, "当前活动状态不允许该操作"),
    EVENT_TIME_INVALID(30003, "活动时间不合法"),
    PUBLISH_CHECK_FAILED(30004, "发布校验未通过"),
    SESSION_NOT_FOUND(30005, "场次不存在"),
    SESSION_CONFLICT(30006, "该场地在所选时间段已有安排"),
    SESSION_CLOSED(30007, "该场次已关闭报名"),
    REGISTRATION_CLOSED(30008, "报名已截止"),

    // ---------- 4xxxx 票种与库存 ----------
    TICKET_NOT_FOUND(40001, "票种不存在"),
    STOCK_NOT_ENOUGH(40002, "该票种已售罄"),
    SALE_WINDOW_CLOSED(40003, "不在售票时间内"),
    TICKET_OFFLINE(40004, "该票种已下架"),
    TICKET_SESSION_MISMATCH(40005, "票种与场次不匹配"),
    STOCK_OVER_CAPACITY(40006, "库存总量超过场次名额"),
    TICKET_REQUIRES_PAYMENT(40007, "该票种需通过订单支付"),

    // ---------- 5xxxx 报名 ----------
    ALREADY_REGISTERED(50001, "你已报名该场次"),
    REGISTRATION_NOT_FOUND(50002, "报名记录不存在"),
    REGISTRATION_STATUS_INVALID(50003, "当前报名状态不允许该操作"),
    REFUND_NOT_ALLOWED(50004, "该票不支持退票"),

    // ---------- 6xxxx 订单与支付 ----------
    ORDER_NOT_FOUND(60001, "订单不存在"),
    ORDER_STATUS_INVALID(60002, "当前订单状态不允许该操作"),
    ORDER_EXPIRED(60003, "订单已超时关闭"),
    ORDER_ALREADY_PAID(60004, "订单已支付，请勿重复支付"),
    PAY_AMOUNT_MISMATCH(60005, "支付金额与订单金额不一致"),
    PAY_CALLBACK_DUPLICATED(60006, "重复的支付回调"),

    // ---------- 7xxxx 核验 ----------
    TICKET_CODE_INVALID(70001, "票码无效"),
    TICKET_DUPLICATED_CHECKIN(70002, "该票已核验，请勿重复入场"),
    WRONG_SESSION(70003, "该票不属于当前场次"),
    CHECKIN_WINDOW_CLOSED(70004, "不在可入场时间内"),
    TICKET_CANCELLED(70005, "该票已取消或已退"),

    // ---------- 8xxxx 智能体 ----------
    AGENT_ERROR(80001, "智能体暂时无法回答，请稍后再试"),
    TOOL_EXEC_FAILED(80002, "工具执行失败"),
    PENDING_ACTION_EXPIRED(80003, "待确认操作已失效，请重新发起"),

    // ---------- 9xxxx 系统 ----------
    INTERNAL_ERROR(90001, "服务器开小差了，请稍后再试", 500),
    DB_ERROR(90002, "数据处理失败", 500);

    private final int code;
    private final String message;
    private final int httpStatus;

    ErrorCode(int code, String message) {
        this(code, message, 200);
    }

    ErrorCode(int code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
