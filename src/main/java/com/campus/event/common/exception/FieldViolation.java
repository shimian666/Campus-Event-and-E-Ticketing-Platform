package com.campus.event.common.exception;

/**
 * 参数校验失败时 data 里的单个字段错误，对应文档 3.2.1 的
 * {@code { "field": "sessionId", "message": "场次不能为空" }}。
 */
public record FieldViolation(String field, String message) {
}
