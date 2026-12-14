package com.campus.event.module.checkin.vo;

import com.campus.event.module.checkin.enums.CheckinResult;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 扫码核验的出参（文档 11.4.1）。
 *
 * <p>五种结果共用一个对象，按 result 决定哪些字段有值——前端不需要为每个码定义一套类型：
 * <ul>
 *   <li>SUCCESS：holderName / ticketTypeName / sessionTitle / checkInTime；</li>
 *   <li>DUPLICATE：firstCheckInTime；</li>
 *   <li>WRONG_SESSION：actualSessionId / actualSessionTitle；</li>
 *   <li>EXPIRED：allowedFrom（场次已结束时为空）；</li>
 *   <li>INVALID：只有 result。</li>
 * </ul>
 */
@Data
public class CheckinScanVO {

    private CheckinResult result;

    private Long registrationId;

    /** 持票人脱敏姓名：张三 → 张* */
    private String holderName;

    private String ticketTypeName;

    private String sessionTitle;

    /** 本次入场时间，仅 SUCCESS 有值 */
    private LocalDateTime checkInTime;

    /** 首次入场时间，仅 DUPLICATE 有值 */
    private LocalDateTime firstCheckInTime;

    /** 票实际所属场次，仅 WRONG_SESSION 有值 */
    private Long actualSessionId;

    private String actualSessionTitle;

    /** 最早可入场时间，仅 EXPIRED（未到时间）有值 */
    private LocalDateTime allowedFrom;
}
