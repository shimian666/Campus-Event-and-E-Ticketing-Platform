package com.campus.event.module.user.vo;

import com.campus.event.module.user.entity.SysUser;
import com.campus.event.module.user.enums.UserRole;

import java.time.LocalDateTime;

/**
 * 用户出参，注册 / 登录 / me / 用户列表四处共用。
 *
 * <p>刻意没有 password 字段：不是靠 @JsonIgnore 藏起来，而是压根不在类型里，
 * 反序列化、复制、日志都拿不到摘要（文档 19.1 S1）。
 */
public record UserVO(
        Long id,
        String username,
        String realName,
        String studentNo,
        UserRole role,
        Integer status,
        LocalDateTime createdAt
) {

    /**
     * 实体转出参，AuthService 与 UserService 共用，避免两处各写一遍字段顺序。
     */
    public static UserVO of(SysUser user) {
        return new UserVO(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getStudentNo(),
                user.getRole(),
                user.getStatus(),
                user.getCreatedAt()
        );
    }
}
