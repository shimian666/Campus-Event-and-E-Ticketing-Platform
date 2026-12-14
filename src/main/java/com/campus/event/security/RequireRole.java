package com.campus.event.security;

import com.campus.event.module.user.enums.UserRole;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口角色限制：满足其中任一角色才放行，否则 403 / 20003。
 *
 * <p>由 {@link TokenInterceptor} 读取，可标在方法上（优先）或类上（整类默认）。
 * 只负责「角色对不对」，不负责「这条数据是不是你的」——后者必须在 Service 里
 * 用「id + 归属列 + deleted = 0」的条件查询做，文档 2.3 的「本人」口径。
 *
 * <pre>
 * &#64;RequireRole(UserRole.ADMIN)
 * &#64;PutMapping("/api/users/{id}/status")
 * </pre>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    UserRole[] value();
}
