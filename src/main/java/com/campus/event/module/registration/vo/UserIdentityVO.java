package com.campus.event.module.registration.vo;

import lombok.Data;

/**
 * 报名人账号资料里的实名信息，只用于两件事：实名票校验、票面姓名脱敏。
 *
 * <p>只查 sys_user 的两列，不把 UserVO 借过来用——M6 不需要手机号、邮箱与角色。
 */
@Data
public class UserIdentityVO {

    private String realName;

    private String studentNo;
}
