package com.campus.event.module.registration.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报名预览（文档 14.5.5 的「只做校验不写库」结果）。
 *
 * <p>它是确认摘要的数据源：工具拿它拼 summary 与 detail，用户点确认后
 * 再由确认接口重新执行一次真正的报名，不复用这里的判断结果。
 */
@Data
public class AgentRegistrationPreviewVO {

    private Long eventId;

    private String eventTitle;

    private Long sessionId;

    private String sessionTitle;

    private LocalDateTime startTime;

    private String venueName;

    private Long ticketTypeId;

    private String ticketTypeName;

    /** FREE / REALNAME */
    private String ticketType;

    private BigDecimal amount;
}
