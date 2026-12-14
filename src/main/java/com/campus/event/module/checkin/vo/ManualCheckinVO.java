package com.campus.event.module.checkin.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 手动补签的出参（文档 11.3 第 5 条）。
 */
@Data
public class ManualCheckinVO {

    private Long registrationId;

    private String registrationNo;

    private RegistrationStatus status;

    private LocalDateTime checkInTime;

    /** 本次调用是否真的完成了签到；已签到过时返回 false */
    private boolean changed;
}
