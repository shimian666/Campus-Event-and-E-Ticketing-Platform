package com.campus.event.module.stat.vo;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "CSV 导出的一行，列顺序与文档 13.4.2 一致")
public class ExportRowVO {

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
    private String ticketName;

    @Schema(description = "报名金额，两位小数字符串", example = "120.00")
    private BigDecimal amount;

    @Schema(description = "报名状态，取值 REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "CHECKED_IN")
    private String status;

    @Schema(description = "报名时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;

    @Schema(description = "签到时间，未签到为空", example = "2026-12-20 19:00:00")
    private LocalDateTime checkInTime;
}
