package com.campus.event.module.checkin.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 签到名单导出的一行（文档 11.2「名单导出」）。
 *
 * <p>导出面向组织者本人，学号与姓名按原值给出——名单要能核对到场人是谁，
 * 脱敏会让这份文件失去用途。越权防护由 Service 的归属校验承担。
 */
@Data
public class CheckinExportRowVO {

    private String registrationNo;

    private String ticketCode;

    private String realName;

    private String studentNo;

    private String sessionTitle;

    private String ticketTypeName;

    /** REGISTERED / CHECKED_IN / CANCELLED / REFUNDED */
    private String status;

    private LocalDateTime checkInTime;
}
