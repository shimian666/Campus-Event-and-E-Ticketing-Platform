package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 我的票夹里的一条（文档 9.4.3 的响应示例）。
 *
 * <p>canCancel / canCheckIn 由服务端算好下发，前端不做状态推导——
 * 规则只存在 Service 一处，改规则时前端不会漏改（文档 9.7）。
 */
@Data
public class MyRegistrationItemVO {

    private Long id;

    private String registrationNo;

    private Long eventId;

    private String eventTitle;

    private String coverUrl;

    private Long sessionId;

    private String sessionTitle;

    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String ticketTypeName;

    private BigDecimal amount;

    private RegistrationStatus status;

    private LocalDateTime checkInTime;

    private LocalDateTime createdAt;

    /** 不可取消时为 false，原因不在这里解释，取消接口会返回具体文案 */
    private boolean canCancel;

    /** 只有未签到且落在入场时间窗内才为 true */
    private boolean canCheckIn;
}
