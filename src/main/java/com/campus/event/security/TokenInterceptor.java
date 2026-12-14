package com.campus.event.security;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.user.enums.UserRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.List;

/**
 * 令牌拦截器：把 Authorization 头里的令牌还原成 {@link CurrentUser}，并做角色判定。
 *
 * <p>三个设计点：
 * <ul>
 *   <li>不查库。只在令牌上做验签，代价是管理员改角色或禁用账号后旧令牌到期前仍有效，
 *       这一点文档 4.5.1 已明确接受；</li>
 *   <li>拦截器里直接抛 BizException，不自己拼 JSON。preHandle 抛出的异常会走
 *       DispatcherServlet 的 HandlerExceptionResolver，被 GlobalExceptionHandler 接住，
 *       401/403 的外壳与文案只有一处定义；</li>
 *   <li>公开接口仍尝试解析令牌：带令牌就注入身份（详情页要返回「我的报名」），
 *       不带也放行。</li>
 * </ul>
 *
 * <p>线程变量在 afterCompletion 清理，不在 postHandle——handler 抛异常时 postHandle 不执行。
 */
@Component
public class TokenInterceptor implements HandlerInterceptor {

    private static final String HEADER = "Authorization";
    private static final String BEARER = "Bearer ";

    /** 完全匿名：注册、登录，以及模拟网关的支付回调（文档 10.4.3「内网 / 模拟放行」）。 */
    private static final List<String> ANONYMOUS_PATHS =
            List.of("/api/auth/register", "/api/auth/login", "/api/payments/callback");

    /**
     * 匿名可读：活动列表与详情、活动下的场次列表（文档 6.2、7.3）。
     *
     * <p>场地不在其中：文档 5.3 明确列表与详情都要求登录，可用性预检还限 ORGANIZER / ADMIN。
     * 若把 /api/venues 放进来，预检接口会因为「公开读直接放行」而跳过 @RequireRole。
     */
    private static final List<String> OPEN_READ_PREFIXES = List.of("/api/events");

    /**
     * 场次详情匿名可读（文档 7.3 第 27 条「匿名（公开活动）」），但同前缀下的余量查询
     * 明确要求登录，所以按后缀排除，而不是整段前缀放行——整段放行会让
     * /api/sessions/{id}/availability 在未登录时也返回数据。
     *
     * <p>票种两个 GET 同理（文档 8.3 第 1、2 条「匿名（公开活动）」）：列表与详情公开，
     * /api/ticket-types/{id}/availability 要求登录，它同时是 M11 工具的数据源。
     */
    private static final String SESSION_PREFIX = "/api/sessions";
    private static final String TICKET_PREFIX = "/api/ticket-types";
    private static final String AVAILABILITY_SUFFIX = "/availability";

    private final JwtService jwtService;

    public TokenInterceptor(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = resolveToken(request);

        if (token == null) {
            if (isAnonymous(request) || isOpenRead(request)) {
                return true;
            }
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }

        LoginUser user = jwtService.parse(token);
        CurrentUser.set(user);

        if (isAnonymous(request) || isOpenRead(request)) {
            return true;
        }
        checkRole(handler, user);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, @Nullable Exception ex) {
        CurrentUser.clear();
    }

    /**
     * 只认 {@code Authorization: Bearer xxx}，与文档 3.4.1 一致；
     * 兼容前端旧代码里直接传 token 头的情况，两处都读。
     */
    private String resolveToken(HttpServletRequest request) {
        String authorization = request.getHeader(HEADER);
        if (authorization != null && authorization.startsWith(BEARER)) {
            String token = authorization.substring(BEARER.length()).trim();
            return token.isEmpty() ? null : token;
        }
        String legacy = request.getHeader("token");
        return legacy == null || legacy.isEmpty() ? null : legacy;
    }

    private boolean isAnonymous(HttpServletRequest request) {
        String path = request.getRequestURI();
        return ANONYMOUS_PATHS.contains(path) || path.equals("/error");
    }

    private boolean isOpenRead(HttpServletRequest request) {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        String path = request.getRequestURI();
        if (path.startsWith(SESSION_PREFIX) || path.startsWith(TICKET_PREFIX)) {
            return !path.endsWith(AVAILABILITY_SUFFIX);
        }
        return OPEN_READ_PREFIXES.stream().anyMatch(path::startsWith);
    }

    /**
     * 方法上的注解优先于类上的；没有注解表示「登录即可，不限角色」。
     */
    private void checkRole(Object handler, LoginUser user) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return;
        }
        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole == null) {
            return;
        }
        UserRole[] allowed = requireRole.value();
        if (Arrays.stream(allowed).noneMatch(user::is)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }
}
