package com.campus.event.module.user.vo;

/**
 * 登录成功出参（文档 4.4.2）。
 *
 * @param token      JWT，前端存 Pinia 并放进 Authorization 头
 * @param tokenType  固定 Bearer，前端拼请求头用
 * @param expiresIn  有效秒数，前端可据此做无感刷新或倒计时
 * @param user       用户信息，供前端渲染菜单
 */
public record LoginVO(
        String token,
        String tokenType,
        long expiresIn,
        UserVO user
) {
}
