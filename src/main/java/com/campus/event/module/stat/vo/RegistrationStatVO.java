package com.campus.event.module.stat.vo;

import lombok.Data;

/**
 * 报名口径统计（文档 13.6）：
 * 报名数只算 REGISTERED + CHECKED_IN，不含取消与退票；签到数以报名状态为准。
 */
@Data
public class RegistrationStatVO {

    private long registrationCount;

    private long checkInCount;

    private long cancelledCount;

    private long refundedCount;
}
