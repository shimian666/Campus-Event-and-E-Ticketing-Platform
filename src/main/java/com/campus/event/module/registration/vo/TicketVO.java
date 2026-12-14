package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 电子票票面（文档 9.4.4 的响应示例）。
 *
 * <p>刻意脱敏：holderName 只显示姓，不含学号与手机号。二维码内容里只有 ticketCode，
 * 即使票面截图外传，也拿不到完整的个人信息。
 */
@Data
public class TicketVO {

    private Long registrationId;

    private String registrationNo;

    private String ticketCode;

    /** 张* —— 仅姓氏，真实姓名不完整下发 */
    private String holderName;

    private String eventTitle;

    private String sessionTitle;

    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String ticketTypeName;

    private RegistrationStatus status;

    /** 活动须知（event_info.notice），票面下方的入场提示 */
    private String notice;

    /** 二维码图片地址，前端用 <img> 直接引用 */
    private String qrcodeUrl;
}
