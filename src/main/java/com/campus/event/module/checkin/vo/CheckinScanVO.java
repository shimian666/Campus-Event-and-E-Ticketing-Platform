package com.campus.event.module.checkin.vo;

import com.campus.event.module.checkin.enums.CheckinResult;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "扫码核验出参，按核验结果决定哪些字段有值")
public class CheckinScanVO {

    @Schema(description = "核验结果，取值 SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION", example = "SUCCESS")
    private CheckinResult result;

    @Schema(description = "关联的报名 ID，失败时的无效票为空", example = "1")
    private Long registrationId;

    /** 持票人脱敏姓名：张三 → 张* */
    @Schema(description = "持票人脱敏姓名，如 张三 → 张*", example = "张*")
    private String holderName;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "票所属场次标题", example = "决赛场")
    private String sessionTitle;

    /** 本次入场时间，仅 SUCCESS 有值 */
    @Schema(description = "本次入场时间，仅 SUCCESS 有值", example = "2026-12-20 19:00:00")
    private LocalDateTime checkInTime;

    /** 首次入场时间，仅 DUPLICATE 有值 */
    @Schema(description = "首次入场时间，仅 DUPLICATE 有值", example = "2026-12-20 19:00:00")
    private LocalDateTime firstCheckInTime;

    /** 票实际所属场次，仅 WRONG_SESSION 有值 */
    @Schema(description = "票实际所属场次 ID，仅 WRONG_SESSION 有值", example = "1")
    private Long actualSessionId;

    @Schema(description = "票实际所属场次标题，仅 WRONG_SESSION 有值", example = "决赛场")
    private String actualSessionTitle;

    /** 最早可入场时间，仅 EXPIRED（未到时间）有值 */
    @Schema(description = "最早可入场时间，仅 EXPIRED 且未到入场时间时有值", example = "2026-12-20 18:00:00")
    private LocalDateTime allowedFrom;
}
