package com.campus.event.module.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 可分配核验员（文档 4.4.3 的 GET /api/users/checkers）。
 *
 * <p>phone 是脱敏后的值（138****1234），组织者只需要能对上人，
 * 不需要拿到完整号码。
 */
@Schema(description = "可分配核验员，手机号已脱敏")
public record CheckerVO(
        @Schema(description = "核验员用户 ID", example = "1")
        Long id,
        @Schema(description = "真实姓名")
        String realName,
        @Schema(description = "脱敏手机号，只保留前三位与后四位", example = "138****1234")
        String phone
) {
}
