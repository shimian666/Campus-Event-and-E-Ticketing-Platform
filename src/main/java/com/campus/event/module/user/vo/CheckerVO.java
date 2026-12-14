package com.campus.event.module.user.vo;

/**
 * 可分配核验员（文档 4.4.3 的 GET /api/users/checkers）。
 *
 * <p>phone 是脱敏后的值（138****1234），组织者只需要能对上人，
 * 不需要拿到完整号码。
 */
public record CheckerVO(
        Long id,
        String realName,
        String phone
) {
}
