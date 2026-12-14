package com.campus.event.security;

import com.campus.event.module.user.enums.UserRole;

/**
 * 从 JWT 还原出来的登录身份，只放「谁、什么角色」两个事实。
 *
 * <p>刻意不带 password、status、realName：令牌里的东西不查库，
 * 需要最新资料时由 GET /api/auth/me 现查（角色可能已被管理员改动，文档 4.4.3）。
 *
 * @param id       用户 id，对应 JWT 的 sub
 * @param username 登录账号，仅用于日志
 * @param role     角色，对应 sys_user.role
 */
public record LoginUser(Long id, String username, UserRole role) {

    public boolean is(UserRole target) {
        return role == target;
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    /**
     * 组织者本人或管理员：文档里「ORGANIZER 本人 / ADMIN」这一档权限的统一写法。
     */
    public boolean isOrganizerOrAdmin() {
        return role == UserRole.ORGANIZER || role == UserRole.ADMIN;
    }
}
