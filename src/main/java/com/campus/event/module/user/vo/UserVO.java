package com.campus.event.module.user.vo;

import com.campus.event.module.user.entity.SysUser;
import com.campus.event.module.user.enums.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 用户出参，注册 / 登录 / me / 用户列表四处共用。
 *
 * <p>刻意没有 password 字段：不是靠 @JsonIgnore 藏起来，而是压根不在类型里，
 * 反序列化、复制、日志都拿不到摘要（文档 19.1 S1）。
 */
@Schema(description = "用户信息出参，不含密码摘要")
public record UserVO(
        @Schema(description = "用户 ID", example = "1")
        Long id,
        @Schema(description = "登录账号")
        String username,
        @Schema(description = "真实姓名，可空")
        String realName,
        @Schema(description = "学号，可空", example = "2023010101")
        String studentNo,
        @Schema(description = "角色：PARTICIPANT / ORGANIZER / CHECKER / ADMIN", example = "PARTICIPANT")
        UserRole role,
        @Schema(description = "账号状态：1 正常 / 0 禁用", example = "1")
        Integer status,
        @Schema(description = "创建时间", example = "2026-12-20 19:00:00")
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
