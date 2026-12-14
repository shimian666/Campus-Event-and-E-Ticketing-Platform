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

    INTERNAL_ERROR(90001, "服务器开小差了，请稍后再试"),
    DB_ERROR(90002, "数据处理失败");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
