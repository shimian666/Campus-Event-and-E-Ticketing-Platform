package com.campus.event.module.user.controller;

import com.campus.event.common.result.Result;
import com.campus.event.module.user.dto.LoginRequest;
import com.campus.event.module.user.dto.RegisterRequest;
import com.campus.event.module.user.service.AuthService;
import com.campus.event.module.user.vo.LoginVO;
import com.campus.event.module.user.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口，路径与文档附录 A 的 1—4 条一一对应。
 *
 * <p>Controller 只做参数绑定与结果包装，任何状态判断、查重、密码校验都在 Service。
 * register 与 login 已在 TokenInterceptor 的匿名白名单里；logout 与 me 需要令牌。
 */
@Tag(name = "M1 认证", description = "注册、登录、登出与当前用户（文档第 4 章）")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "注册参与者账号",
            description = "账号与学号唯一；角色固定 PARTICIPANT，不接受前端指定。注册成功不签发令牌，前端跳转登录页。"
                    + "匿名接口。")
    @PostMapping("/register")
    public Result<UserVO> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(request), "注册成功");
    }

    @Operation(summary = "登录并签发 JWT",
            description = "BCrypt 校验密码，成功后签发 24 小时有效的令牌；账号禁用返回 20004，密码错误返回 20005。"
                    + "匿名接口。")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request), "登录成功");
    }

    @Operation(summary = "登出并记录审计",
            description = "令牌无状态，服务端不维护会话；本接口只写 USER_LOGIN 类审计，前端负责清除本地令牌。")
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok(null, "已退出登录");
    }

    @Operation(summary = "当前登录用户信息",
            description = "从 JWT 取 userId 后回查用户表，返回脱敏后的资料；令牌过期返回 20002，前端据此跳登录页。")
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.me());
    }
}
