package com.campus.event.common.query;

/**
 * 排序白名单的一项：前端字段名与物理列名。
 *
 * <p>每个列表接口声明一个枚举实现本接口，枚举常量就是该接口允许排序的全部字段。
 * 列名写死在枚举里，不由前端字段名推导——camelCase 转下划线只是多数情况下成立，
 * 猜错会把 ORDER BY 打到不存在的列上，而报错信息不会指出是哪一步猜错了。
 */
public interface SortField {

    /** 前端传入的字段名，如 createdAt */
    String field();

    /** 数据库物理列名，如 created_at */
    String column();
}
