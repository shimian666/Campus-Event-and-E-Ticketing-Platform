package com.campus.event.module.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.query.SortSpec;
import com.campus.event.common.query.SortWhitelist;
import com.campus.event.common.result.PageResult;
import com.campus.event.common.util.Masker;
import com.campus.event.module.audit.enums.AuditAction;
import com.campus.event.module.audit.service.AuditService;
import com.campus.event.module.user.dto.ChangePasswordRequest;
import com.campus.event.module.user.dto.UpdateProfileRequest;
import com.campus.event.module.user.dto.UserQuery;
import com.campus.event.module.user.entity.SysUser;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.module.user.enums.UserSortField;
import com.campus.event.module.user.mapper.SysUserMapper;
import com.campus.event.module.user.service.UserService;
import com.campus.event.module.user.vo.CheckerVO;
import com.campus.event.module.user.vo.UserVO;
import com.campus.event.security.CurrentUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户服务实现。
 */
@Service
public class UserServiceImpl implements UserService {

    private static final int KEYWORD_MAX_LENGTH = 50;

    /** 与改动前的行为一致：不传 sort 按 id 倒序，新注册的用户排在最前 */
    private static final SortSpec DEFAULT_SORT = new SortSpec("id", false);

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserServiceImpl(SysUserMapper sysUserMapper,
                           PasswordEncoder passwordEncoder,
                           AuditService auditService) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateMe(UpdateProfileRequest request) {
        Long userId = CurrentUser.id();
        SysUser current = sysUserMapper.selectById(userId);
        if (current == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }

        // 用实体 updateById：null 字段被 NOT_NULL 策略跳过，等于「不传就不改」
        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setRealName(request.getRealName());
        patch.setPhone(request.getPhone());
        patch.setEmail(request.getEmail());
        sysUserMapper.updateById(patch);

        return UserVO.of(sysUserMapper.selectById(userId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(ChangePasswordRequest request) {
        Long userId = CurrentUser.id();
        SysUser current = sysUserMapper.selectById(userId);
        if (current == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (!passwordEncoder.matches(request.getOldPassword(), current.getPassword())) {
            throw new BizException(ErrorCode.OLD_PASSWORD_WRONG);
        }

        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setPassword(passwordEncoder.encode(request.getNewPassword()));
        sysUserMapper.updateById(patch);
    }

    @Override
    public PageResult<UserVO> page(UserQuery query) {
        SortSpec sort = SortWhitelist.parse(query.getSort(), UserSortField.class, DEFAULT_SORT);

        LambdaQueryWrapper<SysUser> wrapper = Wrappers.<SysUser>lambdaQuery()
                .eq(query.getRole() != null, SysUser::getRole, query.getRole())
                .eq(query.getStatus() != null, SysUser::getStatus, query.getStatus());

        String keyword = query.getKeyword() == null ? null : query.getKeyword().trim();
        if (StringUtils.isNotBlank(keyword)) {
            String safe = keyword.length() > KEYWORD_MAX_LENGTH ? keyword.substring(0, KEYWORD_MAX_LENGTH) : keyword;
            wrapper.and(w -> w.like(SysUser::getUsername, safe).or().like(SysUser::getRealName, safe));
        }
        // 列名来自白名单枚举，不含用户输入；lambda 链上没有 String 列名的 orderBy 重载，只能走 last
        wrapper.last("ORDER BY " + sort.orderBy());

        IPage<SysUser> page = sysUserMapper.selectPage(
                PageResult.toPage(query.getPage(), query.getSize()), wrapper);
        return PageResult.of(page, UserVO::of);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "status 只能为 0 或 1");
        }
        if (id.equals(CurrentUser.id())) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能禁用当前登录的账号");
        }

        SysUser target = sysUserMapper.selectById(id);
        if (target == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        }

        SysUser patch = new SysUser();
        patch.setId(id);
        patch.setStatus(status);
        sysUserMapper.updateById(patch);

        auditService.record(AuditAction.USER_STATUS_CHANGE, "USER", id,
                "{\"from\":" + target.getStatus() + ",\"to\":" + status + "}");
    }

    @Override
    public List<CheckerVO> listCheckers() {
        List<SysUser> checkers = sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getRole, UserRole.CHECKER)
                .eq(SysUser::getStatus, 1)
                .orderByAsc(SysUser::getId));
        return checkers.stream()
                .map(u -> new CheckerVO(u.getId(), u.getRealName(), Masker.phone(u.getPhone())))
                .toList();
    }
}
