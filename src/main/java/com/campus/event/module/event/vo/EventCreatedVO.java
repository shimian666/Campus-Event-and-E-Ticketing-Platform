package com.campus.event.module.event.vo;

import com.campus.event.module.event.enums.EventStatus;

/**
 * 创建活动的出参（文档 6.4.3 的 {@code data: { id, status }}）。
 *
 * <p>status 永远是 DRAFT，仍显式返回：前端据此直接渲染草稿页，不用猜。
 */
public record EventCreatedVO(Long id, EventStatus status) {
}
