package com.campus.event.module.user.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.user.dto.ChangePasswordRequest;
import com.campus.event.module.user.dto.UpdateProfileRequest;
import com.campus.event.module.user.dto.UserQuery;
import com.campus.event.module.user.vo.CheckerVO;
import com.campus.event.module.user.vo.UserVO;

import java.util.List;

/**
 * M1 用户服务：本人资料维护 + 管理员侧的账号管理。
 *
 * <p>凡涉及「本人」的方法都从 CurrentUser 取 id，签名不带 userId ——
 * 前端传什么都不影响归属判断。
 */
public interface UserService {

    /**
     * 修改本人资料，只处理 realName、phone、email 三项。
     */
    UserVO updateMe(UpdateProfileRequest request);

    /**
     * 修改本人密码。
     *
     * @throws com.campus.event.common.exception.BizException 20008 原密码不正确
     */
    void changePassword(ChangePasswordRequest request);

    /**
     * 管理员分页查看账号，永不返回 password。
     */
    PageResult<UserVO> page(UserQuery query);

    /**
     * 启用 / 禁用账号。
     *
     * @throws com.campus.event.common.exception.BizException 20003 禁用自己 / 10003 用户不存在
     */
    void updateStatus(Long id, Integer status);

    /**
     * 组织者分配核验员时用的候选列表，手机号脱敏。
     */
    List<CheckerVO> listCheckers();
}
