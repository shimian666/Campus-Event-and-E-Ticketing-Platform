package com.campus.event.module.registration.dto;

import lombok.Data;

/**
 * 持票人档案（sys_user 只读投影）。
 * <p>
 * 只取实名票校验要用的两列，不取账号、密码、手机号——票务链路没有理由看到这些。
 * M1 若后续提供 {@code UserService.getProfile(userId)}，这里改成服务调用即可，SQL 不重复写。
 */
@Data
public class TicketHolderRow {

    private Long userId;
    private String realName;
    private String studentNo;
}
