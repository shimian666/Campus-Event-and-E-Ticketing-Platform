package com.campus.event.module.user.controller;

import com.campus.event.common.result.Result;
import com.campus.event.module.user.dto.LoginRequest;
import com.campus.event.module.user.dto.RegisterRequest;
import com.campus.event.module.user.service.AuthService;
import com.campus.event.module.user.vo.LoginVO;
import com.campus.event.module.user.vo.UserVO;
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
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public Result<UserVO> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(request), "注册成功");
    }

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request), "登录成功");
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok(null, "已退出登录");
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.me());
    }
}
