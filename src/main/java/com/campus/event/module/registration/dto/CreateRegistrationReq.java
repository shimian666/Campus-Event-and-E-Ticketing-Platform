package com.campus.event.module.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提交报名请求体（POST /api/registrations，文档 9.4.1）。
 * <p>
 * <b>realName / studentNo 为什么不落库</b>：schema.sql 是唯一真源，registration 表只有
 * user_id，没有实名两列。实名票的姓名与学号只能来自账号档案（sys_user.real_name /
 * student_no）——这也正是「实名」的本意：票跟着账号走，不是跟着一次填表走。
 * 因此这两个字段在这里的作用是<b>一致性校验</b>：传了就与档案比对，不一致直接拒绝（防代报），
 * 不传则按档案放行。不擅自加列，避免与真源 DDL 分叉。
 */
@Data
@Schema(description = "提交报名请求")
public class CreateRegistrationReq {

    @NotNull(message = "场次不能为空")
    @Schema(description = "报名场次 id", example = "31", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long sessionId;

    @NotNull(message = "票种不能为空")
    @Schema(description = "票种 id，必须属于该场次", example = "51", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long ticketTypeId;

    @Size(max = 64, message = "姓名过长")
    @Schema(description = "实名票可选：与账号档案比对用，不落库", example = "熊步云")
    private String realName;

    @Size(max = 32, message = "学号过长")
    @Schema(description = "实名票可选：与账号档案比对用，不落库", example = "2024720439")
    private String studentNo;
}
