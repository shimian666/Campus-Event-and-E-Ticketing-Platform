package com.campus.event.module.checkin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 签到名单导出的一行（文档 11.2「名单导出」）。
 *
 * <p>导出面向组织者本人，学号与姓名按原值给出——名单要能核对到场人是谁，
 * 脱敏会让这份文件失去用途。越权防护由 Service 的归属校验承担。
 */
@Data
@Schema(description = "签到名单导出的一行，姓名与学号按原值给出")
public class CheckinExportRowVO {

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "票码", example = "TC20261220000001")
    private String ticketCode;

    @Schema(description = "持票人真实姓名", example = "张三")
    private String realName;

    @Schema(description = "持票人学号", example = "202312340001")
    private String studentNo;

    @Schema(description = "场次标题", example = "决赛场")
    private String sessionTitle;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    /** REGISTERED / CHECKED_IN / CANCELLED / REFUNDED */
    @Schema(description = "报名状态，取值 REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "CHECKED_IN")
    private String status;

    @Schema(description = "签到时间，未签到为空", example = "2026-12-20 19:00:00")
    private LocalDateTime checkInTime;
}
