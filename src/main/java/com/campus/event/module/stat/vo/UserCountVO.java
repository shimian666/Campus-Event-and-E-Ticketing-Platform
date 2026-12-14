package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 平台用户数（文档 13.2 的「用户数」，按角色拆开便于渲染环形图）。
 * 只统计 deleted=0 的账号。
 */
@Data
@Schema(description = "平台用户数，按角色拆分，只统计未删除账号")
public class UserCountVO {

    @Schema(description = "用户总数", example = "120")
    private long total;

    @Schema(description = "参与者角色用户数", example = "120")
    private long participant;

    @Schema(description = "组织者角色用户数", example = "120")
    private long organizer;

    @Schema(description = "核验员角色用户数", example = "120")
    private long checker;

    @Schema(description = "管理员角色用户数", example = "120")
    private long admin;
}
