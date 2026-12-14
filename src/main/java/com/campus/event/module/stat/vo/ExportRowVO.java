package com.campus.event.module.stat.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CSV 导出的一行，列与文档 13.4.2 规定的顺序一致：
 * 报名单号、票码、姓名、学号、场次、票种、金额、状态、报名时间、签到时间。
 *
 * <p>姓名按文档 19.1 S11 脱敏由调用方决定：导出是线下核对名单，需要真实姓名，
 * 这里保留原名，手机号不导出。
 */
@Data
public class ExportRowVO {

    private String registrationNo;

    private String ticketCode;

    private String realName;

    private String studentNo;

    private String sessionTitle;

    private String ticketName;

    private BigDecimal amount;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime checkInTime;
}
