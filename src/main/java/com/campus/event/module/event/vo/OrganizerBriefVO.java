package com.campus.event.module.event.vo;

import com.campus.event.module.user.enums.UserRole;
import lombok.Data;

/**
 * 活动详情里的组织者摘要。只查 sys_user 的三列，不 import 用户模块的 Entity（文档 2.4.4）。
 */
@Data
public class OrganizerBriefVO {

    private Long id;

    private String realName;

    private UserRole role;
}
