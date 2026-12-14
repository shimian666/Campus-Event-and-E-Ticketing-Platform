package com.campus.event.module.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 登录成功出参（文档 4.4.2）。
 *
 * @param token      JWT，前端存 Pinia 并放进 Authorization 头
 * @param tokenType  固定 Bearer，前端拼请求头用
 * @param expiresIn  有效秒数，前端可据此做无感刷新或倒计时
 * @param user       用户信息，供前端渲染菜单
 */
@Schema(description = "登录成功出参")
public record LoginVO(
        @Schema(description = "JWT，前端存入 Pinia 并放进 Authorization 头")
        String token,
        @Schema(description = "令牌类型，固定 Bearer，前端拼请求头用", example = "Bearer")
        String tokenType,
        @Schema(description = "令牌有效期，单位秒", example = "86400")
        long expiresIn,
        @Schema(description = "登录用户信息，供前端渲染菜单")
        UserVO user
) {
}
