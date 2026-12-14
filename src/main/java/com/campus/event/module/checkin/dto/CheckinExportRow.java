package com.campus.event.module.checkin.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 签到名单导出行（GET /api/checkin/export）。
 * <p>
 * 列顺序严格按文档 11.4.3 / 13.4.2：报名单号、票码、姓名、学号、场次、票种、金额、状态、报名时间、签到时间。
 * 导出与列表不同——线下核对要看到**全量**，所以这里不过滤状态，取消/退票的人也要在名单里
 * （否则现场按名单点名会对不上总人数），只是签到时间为空。
 */
@Data
public class CheckinExportRow {

    private String registrationNo;
    private String ticketCode;
    private String realName;
    private String studentNo;
    private String sessionTitle;
    private String ticketTypeName;
    private BigDecimal amount;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime checkInTime;
}
