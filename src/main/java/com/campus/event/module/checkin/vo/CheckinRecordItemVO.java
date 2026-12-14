package com.campus.event.module.checkin.vo;

import com.campus.event.module.checkin.enums.CheckinResult;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 核验记录列表项（文档 11.3 第 2 条）。
 *
 * <p>失败记录的 registrationId 与 holderName 为空——失败记录按设计不关联报名，
 * 前端显示票码、结果与文案即可。
 */
@Data
public class CheckinRecordItemVO {

    private Long id;

    private String ticketCode;

    private Long registrationId;

    /** 持票人脱敏姓名，失败记录为空 */
    private String holderName;

    private CheckinResult result;

    private String message;

    private String deviceInfo;

    private Long checkerId;

    /** 核验员姓名，取自 sys_user.real_name */
    private String checkerName;

    private Long sessionId;

    private String sessionTitle;

    private LocalDateTime createdAt;
}
