package com.campus.event.common.exception;

import lombok.Getter;

/**
 * 错误码（文档 3.6 错误码总表）。
 * <p>
 * 只收录当前已实现模块用到的码；其余码段（3xxxx 活动场次、4xxxx 票种库存、8xxxx 智能体）
 * 由对应模块负责人按同一格式追加，禁止另建一套数字。
 * <p>
 * 码段划分：1xxxx 通用 / 2xxxx 认证与用户 / 3xxxx 活动场次 / 4xxxx 票种库存 /
 * 5xxxx 报名 / 6xxxx 订单支付 / 7xxxx 核验 / 8xxxx 智能体 / 9xxxx 系统
 */
@Getter
public enum ErrorCode {

    PARAM_INVALID(10001, "参数校验失败"),
    RESOURCE_NOT_FOUND(10003, "数据不存在或已删除"),

    UNAUTHORIZED(20001, "未登录或登录已失效"),
    FORBIDDEN(20003, "无权限执行该操作"),

    // ---------- 3xxxx 活动与场次（M6 报名 / M7 下单前置校验用到） ----------
    EVENT_NOT_FOUND(30001, "活动不存在"),
    EVENT_NOT_PUBLISHED(30002, "活动未发布或已取消"),
    SESSION_NOT_FOUND(30005, "场次不存在"),
    SESSION_NOT_OPEN(30007, "场次未开放报名"),
    SESSION_STARTED(30008, "场次已开始，无法继续该操作"),

    // ---------- 4xxxx 票种与库存（M5 负责，M6 报名 / M7 下单复用同一批码） ----------
    TICKET_NOT_FOUND(40001, "票种不存在"),
    TICKET_SOLD_OUT(40002, "该票种已售罄"),
    TICKET_SALE_CLOSED(40003, "不在售卖时间内"),
    TICKET_OFF_SALE(40004, "该票种已下架"),
    TICKET_WRONG_SESSION(40005, "票种不属于该场次"),
    TICKET_NOT_PAID(40007, "该票种无需下单，请直接报名"),

    // ---------- 5xxxx 报名 ----------
    ALREADY_REGISTERED(50001, "你已报名该场次，无需重复报名"),
    REGISTRATION_NOT_FOUND(50002, "报名记录不存在"),
    REGISTRATION_STATUS_INVALID(50003, "当前报名状态不允许该操作"),
    REFUND_NOT_ALLOWED(50004, "该票不支持退票"),

    // ---------- 6xxxx 订单与支付（M7） ----------
    ORDER_NOT_FOUND(60001, "订单不存在"),
    ORDER_STATUS_INVALID(60002, "当前订单状态不允许该操作"),
    ORDER_EXPIRED(60003, "订单已超时关闭"),
    ORDER_ALREADY_PAID(60004, "订单已支付，请勿重复支付"),
    PAY_AMOUNT_MISMATCH(60005, "支付金额与订单金额不一致"),
    PAY_CALLBACK_DUPLICATED(60006, "重复的支付回调"),

    TICKET_CODE_INVALID(70001, "票码无效，请核对"),
    TICKET_DUPLICATED_CHECKIN(70002, "该票已核验，请勿重复入场"),
    WRONG_SESSION(70003, "该票不属于当前场次"),
    CHECKIN_WINDOW_CLOSED(70004, "不在可入场时间内"),
    TICKET_CANCELLED(70005, "该票已取消或已退"),

    INTERNAL_ERROR(90001, "服务器开小差了，请稍后再试"),
    DB_ERROR(90002, "数据处理失败");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
