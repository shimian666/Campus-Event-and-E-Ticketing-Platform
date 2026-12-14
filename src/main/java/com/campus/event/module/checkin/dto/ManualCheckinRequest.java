package com.campus.event.module.checkin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 手动补签入参（文档 11.3 第 5 条）。
 *
 * <p>只按报名 id 补签，不按票码：现场遇到的是「有这个人、码扫不出来」，
 * 组织者从名单里点人补签，比让检票员手输票码更可靠。
 */
@Data
@Schema(description = "手动补签入参，按报名 ID 补签")
public class ManualCheckinRequest {

    @NotNull(message = "registrationId 不能为空")
    @Schema(description = "待补签的报名 ID", example = "1")
    private Long registrationId;

    /** 补签原因，写进审计与核验记录，便于事后追溯 */
    @Size(max = 200, message = "reason 最长 200 个字符")
    @Schema(description = "补签原因，写入审计与核验记录，最长 200 个字符", example = "票码破损无法扫描")
    private String reason;
}
