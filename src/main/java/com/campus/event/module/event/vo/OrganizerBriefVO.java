package com.campus.event.module.event.vo;

import com.campus.event.module.user.enums.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 活动详情里的组织者摘要。只查 sys_user 的三列，不 import 用户模块的 Entity（文档 2.4.4）。
 */
@Data
@Schema(description = "活动详情中的组织者摘要")
public class OrganizerBriefVO {

    @Schema(description = "组织者用户 ID", example = "1")
    private Long id;

    @Schema(description = "组织者真实姓名", example = "张老师")
    private String realName;

    @Schema(description = "组织者角色，取值 PARTICIPANT / ORGANIZER / CHECKER / ADMIN", example = "ORGANIZER")
    private UserRole role;
}
