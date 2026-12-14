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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "M1 用户", description = "本人资料、密码与管理员用户管理（文档第 4 章）")
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "修改本人资料",
            description = "只能改 realName、studentNo、phone、email；用户名、角色、状态不接受前端传入。只要求登录。")
    @PutMapping("/me")
    public Result<UserVO> updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return Result.ok(userService.updateMe(request), "资料已更新");
    }

    @Operation(summary = "修改本人密码",
            description = "先校验旧密码，不一致返回 20001；新密码 BCrypt 摘要后落库。只要求登录。")
    @PutMapping("/me/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(request);
        return Result.ok(null, "密码已修改");
    }

    @Operation(summary = "用户分页列表（ADMIN）",
            description = "按角色、状态、关键字分页查询；手机号与身份证类字段脱敏后返回。限 ADMIN。")
    @GetMapping
    @RequireRole(UserRole.ADMIN)
    public Result<PageResult<UserVO>> page(@ModelAttribute UserQuery query) {
        return Result.ok(userService.page(query));
    }

    @Operation(summary = "启用或禁用账号（ADMIN）",
            description = "status=1 启用、0 禁用；禁止管理员禁用自己，返回 20003。写 USER_STATUS_CHANGE 审计。限 ADMIN。")
    @PutMapping("/{id}/status")
    @RequireRole(UserRole.ADMIN)
    public Result<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request) {
        userService.updateStatus(id, request.getStatus());
        return Result.ok(null, "状态已更新");
    }

    @Operation(summary = "核验员列表",
            description = "返回状态正常的 CHECKER 账号，供组织者指派现场核验人员。限 ORGANIZER / ADMIN。")
    @GetMapping("/checkers")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<List<CheckerVO>> listCheckers() {
        return Result.ok(userService.listCheckers());
    }
}
