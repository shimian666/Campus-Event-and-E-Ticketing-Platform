package com.campus.event.module.user.enums;

/**
 * sys_user.role 的取值，与需求文档附录 C 一一对应。
 *
 * <p>一个账号只有一种角色，登录链路、鉴权链路、审计链路共用这一套判定，
 * 不存在「既是组织者又是核验员」的账号。
 */
public enum UserRole {

    /** 参与者：默认注册角色，可报名、可看自己的票 */
    PARTICIPANT,

    /** 组织者：发布活动与场次，配置票种 */
    ORGANIZER,

    /** 核验员：现场扫码 */
    CHECKER,

    /** 平台运营：用户管理、审计、广播 */
    ADMIN
}
