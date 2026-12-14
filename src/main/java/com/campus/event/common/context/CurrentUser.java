package com.campus.event.common.context;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 当前登录用户读取入口——**这是全项目唯一的鉴权接缝**。
 * <p>
 * 现状：M1（认证与用户，C 同学负责）的 JwtAuthenticationFilter 还没落地，因此 dev profile 下
 * 允许用请求头模拟登录（X-User-Id / X-User-Role），正式环境该开关必须为 false。
 * <p>
 * 接入 JWT 后只改这个类：把 {@link #userIdOrNull()} / {@link #roleOrNull()} 改成从
 * SecurityContextHolder 取 LoginUser，Controller 一行都不用动。
 * <p>
 * 注意：这不是"先把鉴权放一放"，而是把"谁来告诉我当前用户"收敛到一个类里，
 * 避免三四个 Controller 各自从 Header 里取 userId 然后忘记删。
 */
@Component
public class CurrentUser {

    private static final String HEADER_USER_ID = "X-User-Id";
    private static final String HEADER_USER_ROLE = "X-User-Role";
    private static final String ROLE_ADMIN = "ADMIN";

    private final boolean devFallback;

    public CurrentUser(@Value("${app.auth.dev-fallback:false}") boolean devFallback) {
        this.devFallback = devFallback;
    }

    /**
     * @return 当前用户 id；未登录返回 null（由调用方决定是否要求登录）
     */
    public Long userIdOrNull() {
        if (!devFallback) {
            // TODO M1 接入后：读 SecurityContextHolder 中的 LoginUser.getId()
            return null;
        }
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return null;
        }
        String raw = request.getHeader(HEADER_USER_ID);
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已失效");
        }
    }

    /**
     * 要求登录，否则 20001。
     */
    public Long requireUserId() {
        Long userId = userIdOrNull();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    /**
     * @return 角色大写串（PARTICIPANT / ORGANIZER / CHECKER / ADMIN）；未登录返回 null
     */
    public String roleOrNull() {
        if (!devFallback) {
            // TODO M1 接入后：读 SecurityContextHolder 中的 LoginUser.getRole()
            return null;
        }
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return null;
        }
        String raw = request.getHeader(HEADER_USER_ROLE);
        return StringUtils.hasText(raw) ? raw.trim().toUpperCase() : null;
    }

    /**
     * 要求管理员，否则 20003（文档 3.4：角色不符返回无权限，不返回 404）。
     */
    public void requireAdmin() {
        if (!ROLE_ADMIN.equals(roleOrNull())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }

    private HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletRequestAttributes) {
            return servletRequestAttributes.getRequest();
        }
        return null;
    }
}
