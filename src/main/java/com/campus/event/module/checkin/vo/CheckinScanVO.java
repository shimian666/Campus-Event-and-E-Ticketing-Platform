package com.campus.event.module.checkin.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 扫码核验结果（文档 11.4.1 的 data 部分）。
 * <p>
 * 这里刻意把「五种结果」压成一个 VO 而不是五个类：前端只按 {@code result} 切绿/黄/红三色卡片，
 * 字段做 {@link JsonInclude.Include#NON_NULL} 处理，未命中的字段不出现，
 * 既贴合文档示例，也不会让前端拿到一堆 null 需要判空。
 * <p>
 * 失败时 data 里仍然有 result——这是文档的硬要求：错误码给程序判断，result 给 UI 用，
 * 二者缺一不可（前端要靠 result 决定播什么提示音）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "扫码核验结果")
public class CheckinScanVO {

    @Schema(description = "结果类型", example = "SUCCESS",
            allowableValues = {"SUCCESS", "DUPLICATE", "INVALID", "EXPIRED", "WRONG_SESSION"})
    private String result;

    @Schema(description = "报名 id（仅 SUCCESS / DUPLICATE 有）", example = "208")
    private Long registrationId;

    @Schema(description = "持票人脱敏姓名「张*」（仅 SUCCESS 有）", example = "熊*")
    private String holderName;

    @Schema(description = "票种名称（仅 SUCCESS 有）", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "场次名称（仅 SUCCESS 有）", example = "第一场 19:00")
    private String sessionTitle;

    @Schema(description = "本次核验时间（仅 SUCCESS 有）", example = "2026-12-20 18:52:10")
    private String checkInTime;

    @Schema(description = "首次核验时间（仅 DUPLICATE 有）", example = "2026-12-20 18:52:10")
    private String firstCheckInTime;

    @Schema(description = "票实际所属场次 id（仅 WRONG_SESSION 有）", example = "32")
    private Long actualSessionId;

    @Schema(description = "票实际所属场次名称（仅 WRONG_SESSION 有）", example = "第二场 21:10")
    private String actualSessionTitle;

    @Schema(description = "最早可入场时间（仅 EXPIRED 且「还没到点」时有）", example = "2026-12-20 18:00:00")
    private String allowedFrom;
}
