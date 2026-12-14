package com.campus.event.security;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.user.enums.UserRole;

/**
 * 当前请求的登录身份，线程级 ThreadLocal。
 *
 * <p>由 {@link TokenInterceptor} 在 preHandle 写入、afterCompletion 清理，
 * 业务层（Service / Mapper 调用处）只读它，不再层层透传 userId 参数。
 *
 * <p>三条使用约定：
 * <ul>
 *   <li>Service 里取本人 id 用 {@code CurrentUser.id()}，方法签名不带 userId；</li>
 *   <li>真正需要拒绝匿名的地方调 {@code CurrentUser.require()} 或 {@code CurrentUser.id()}，
 *       没登录取到 null 时直接抛 20001，不会写出 user_id = null 的脏数据；</li>
 *   <li>清理必须放在 afterCompletion，不要放 postHandle——handler 抛异常时 postHandle 不执行，
 *       线程池复用下会把上一个请求的用户身份带给下一个请求。</li>
 * </ul>
 */
public final class CurrentUser {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private CurrentUser() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    /**
     * 可能为 null：公开接口（活动列表、活动详情）允许匿名访问，
     * 需要「登录了就给个性化字段、没登录就返回 null」的场景用它。
     */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /**
     * 必须已登录：未登录抛 20001，由 GlobalExceptionHandler 输出 HTTP 401。
     */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    public static Long id() {
        return require().id();
    }

    public static UserRole role() {
        return require().role();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
