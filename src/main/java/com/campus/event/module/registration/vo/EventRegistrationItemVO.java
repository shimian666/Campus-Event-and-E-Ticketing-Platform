package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动报名名单里的一条（文档 9.4.7）。
 *
 * <p>realName 对组织者下发全名——现场对名单必须用全名；学号与手机号一律脱敏，
 * 名单页不需要完整联系方式，泄露成本却很高（文档 19.1 S11）。
 */
@Data
public class EventRegistrationItemVO {

    private Long id;

    private String registrationNo;

    private String ticketCode;

    private Long userId;

    private String realName;

    /** 2023****34，由 Service 脱敏 */
    private String studentNo;

    /** 138****1234，由 Service 脱敏 */
    private String phone;

    private String ticketTypeName;

    private RegistrationStatus status;

    private LocalDateTime checkInTime;

    private LocalDateTime createdAt;
}
