package com.campus.event.module.session.dto;

import com.campus.event.module.session.enums.SessionStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 创建场次入参（文档 7.4.1 的 POST /api/events/{eventId}/sessions）。
 *
 * <p>字段级只校验「格式与取值范围」，跨字段规则全部在 Service：
 * 时间是否落在活动区间内、单场是否超过 12 小时、场地容量是否够、时段是否冲突——
 * 这些都要读库，写在注解里做不到。
 */
@Data
public class SessionCreateRequest {

    @NotBlank(message = "场次名称不能为空")
    @Size(max = 128, message = "场次名称最长 128 个字符")
    private String title;

    /** 可空：线上活动不填场地，冲突检测直接跳过 */
    private Long venueId;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    @NotNull(message = "场次名额不能为空")
    @Min(value = 1, message = "场次名额至少为 1")
    private Integer capacity;

    /** 可空，默认 OPEN；创建时就关闭用于「先配票种、后放票」的场景 */
    private SessionStatus status;
}
