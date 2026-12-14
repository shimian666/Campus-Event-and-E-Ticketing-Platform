package com.campus.event.module.user.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.audit.enums.AuditAction;
import com.campus.event.module.audit.service.AuditService;
import com.campus.event.module.user.dto.LoginRequest;
import com.campus.event.module.user.dto.RegisterRequest;
import com.campus.event.module.user.entity.SysUser;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.module.user.mapper.SysUserMapper;
import com.campus.event.module.user.service.AuthService;
import com.campus.event.module.user.vo.LoginVO;
import com.campus.event.module.user.vo.UserVO;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.JwtService;
import com.campus.event.security.LoginUser;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 认证实现。
 *
 * <p>注册与登录的两个共性判断：查重只是给友好提示，唯一索引才是并发下的真保障；
 * 登录失败不区分「账号不存在」与「密码错」，避免账号枚举。
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final int STATUS_ENABLED = 1;

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthServiceImpl(SysUserMapper sysUserMapper,
                           PasswordEncoder passwordEncoder,
                           JwtService jwtService,
                           AuditService auditService) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO register(RegisterRequest request) {
        String username = request.getUsername().trim();
        String studentNo = blankToNull(request.getStudentNo());

        if (sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username)) > 0) {
            throw new BizException(ErrorCode.USERNAME_EXISTS);
        }
        if (studentNo != null
                && sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getStudentNo, studentNo)) > 0) {
            throw new BizException(ErrorCode.STUDENT_NO_EXISTS);
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(blankToNull(request.getRealName()));
        user.setStudentNo(studentNo);
        user.setPhone(blankToNull(request.getPhone()));
        user.setEmail(blankToNull(request.getEmail()));
        user.setRole(UserRole.PARTICIPANT);
        user.setStatus(STATUS_ENABLED);

        try {
            sysUserMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 上面的查重挡不住并发：两个请求同时通过查重时，只有唯一索引能拦住
            throw mapDuplicateKey(e);
        }
        // 再查一次：created_at 由数据库默认值写入，内存里的实体拿不到，直接返回会是 null
        return UserVO.of(sysUserMapper.selectById(user.getId()));
    }

    @Override
    public LoginVO login(LoginRequest request) {
        SysUser user = sysUserMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, request.getUsername().trim()));

        if (user == null) {
            throw new BizException(ErrorCode.BAD_CREDENTIALS);
        }
        if (!Integer.valueOf(STATUS_ENABLED).equals(user.getStatus())) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.BAD_CREDENTIALS);
        }

        String token = jwtService.issue(new LoginUser(user.getId(), user.getUsername(), user.getRole()));
        auditService.recordBy(user.getId(), AuditAction.USER_LOGIN, "USER", user.getId(), null);

        return new LoginVO(token, "Bearer", jwtService.getExpireSeconds(), UserVO.of(user));
    }

    @Override
    public UserVO me() {
        SysUser user = sysUserMapper.selectById(CurrentUser.id());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (!Integer.valueOf(STATUS_ENABLED).equals(user.getStatus())) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }
        return UserVO.of(user);
    }

    @Override
    public void logout() {
        LoginUser user = CurrentUser.require();
        auditService.recordBy(user.id(), AuditAction.USER_LOGOUT, "USER", user.id(), null);
    }

    /**
     * 空串必须变成 null：uk_user_student_no 对空串也生效，
     * 多个不填学号的账号会互相撞唯一键，而 NULL 不受唯一约束限制。
     */
    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private BizException mapDuplicateKey(DuplicateKeyException e) {
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (message.contains("uk_user_username")) {
            return new BizException(ErrorCode.USERNAME_EXISTS);
        }
        if (message.contains("uk_user_student_no")) {
            return new BizException(ErrorCode.STUDENT_NO_EXISTS);
        }
        // 认不出的唯一键冲突交给 GlobalExceptionHandler 按数据库异常处理，不硬猜
        throw e;
    }
}
