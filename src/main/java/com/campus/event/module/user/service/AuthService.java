package com.campus.event.module.user.service;

import com.campus.event.module.user.dto.LoginRequest;
import com.campus.event.module.user.dto.RegisterRequest;
import com.campus.event.module.user.vo.LoginVO;
import com.campus.event.module.user.vo.UserVO;

/**
 * M1 认证服务：注册、登录、当前用户、登出。
 *
 * <p>本接口不承载任何业务规则，只解决「账号能不能登进来」和「令牌怎么发出去」；
 * 「谁能报名哪场活动」属于 M6，不在这里判断。
 */
public interface AuthService {

    /**
     * 注册参与者账号，角色固定 PARTICIPANT、状态固定 1。
     *
     * @throws com.campus.event.common.exception.BizException 20006 账号重复 / 20007 学号重复
     */
    UserVO register(RegisterRequest request);

    /**
     * 登录并签发令牌。
     *
     * @throws com.campus.event.common.exception.BizException 20004 账号禁用 / 20005 账号或密码错误
     */
    LoginVO login(LoginRequest request);

    /**
     * 当前登录用户的最新资料，现查库，不回显令牌里的快照。
     */
    UserVO me();

    /**
     * 登出：写一条 USER_LOGOUT 审计。令牌是无状态的，服务端不做失效处理。
     */
    void logout();
}
