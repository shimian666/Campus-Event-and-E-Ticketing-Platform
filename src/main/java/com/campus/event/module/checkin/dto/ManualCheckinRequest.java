package com.campus.event.module.checkin.dto;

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
public class ManualCheckinRequest {

    @NotNull(message = "registrationId 不能为空")
    private Long registrationId;

    /** 补签原因，写进审计与核验记录，便于事后追溯 */
    @Size(max = 200, message = "reason 最长 200 个字符")
    private String reason;
}
