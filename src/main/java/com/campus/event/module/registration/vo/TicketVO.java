package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 电子票票面（文档 9.4.4 的响应示例）。
 *
 * <p>刻意脱敏：holderName 只显示姓，不含学号与手机号。二维码内容里只有 ticketCode，
 * 即使票面截图外传，也拿不到完整的个人信息。
 */
@Data
@Schema(description = "电子票票面")
public class TicketVO {

    @Schema(description = "报名 id", example = "1")
    private Long registrationId;

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "票码，也是二维码内容", example = "TC20261220000001")
    private String ticketCode;

    /** 张* —— 仅姓氏，真实姓名不完整下发 */
    @Schema(description = "持票人姓名，仅显示姓氏", example = "张*")
    private String holderName;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "场地名称，线上活动为空", example = "大学生活动中心")
    private String venueName;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "REGISTERED")
    private RegistrationStatus status;

    /** 活动须知（event_info.notice），票面下方的入场提示 */
    @Schema(description = "活动须知，票面下方的入场提示", example = "请提前 30 分钟入场")
    private String notice;

    /** 二维码图片地址，前端用 <img> 直接引用 */
    @Schema(description = "二维码图片地址", example = "/api/registrations/1/qrcode")
    private String qrcodeUrl;
}
