package com.campus.event.module.user.controller;

import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.module.user.dto.ChangePasswordRequest;
import com.campus.event.module.user.dto.UpdateProfileRequest;
import com.campus.event.module.user.dto.UpdateStatusRequest;
import com.campus.event.module.user.dto.UserQuery;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.module.user.service.UserService;
import com.campus.event.module.user.vo.CheckerVO;
import com.campus.event.module.user.vo.UserVO;
import com.campus.event.security.RequireRole;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户接口，路径与文档附录 A 的 5—9 条一一对应。
 *
 * <p>「本人」类接口（/me、/me/password）不限角色，只要求登录；
 * 管理类接口用 @RequireRole 限制，禁止自锁的判断在 Service 里做。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PutMapping("/me")
    public Result<UserVO> updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return Result.ok(userService.updateMe(request), "资料已更新");
    }

    @PutMapping("/me/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(request);
        return Result.ok(null, "密码已修改");
    }

    @GetMapping
    @RequireRole(UserRole.ADMIN)
    public Result<PageResult<UserVO>> page(@ModelAttribute UserQuery query) {
        return Result.ok(userService.page(query));
    }

    @PutMapping("/{id}/status")
    @RequireRole(UserRole.ADMIN)
    public Result<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request) {
        userService.updateStatus(id, request.getStatus());
        return Result.ok(null, "状态已更新");
    }

    @GetMapping("/checkers")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<List<CheckerVO>> listCheckers() {
        return Result.ok(userService.listCheckers());
    }
}
