package com.campus.event.module.session.dto;

import com.campus.event.module.session.enums.SessionStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 修改场次入参（文档 7.4.3 的 PUT /api/sessions/{id}）。
 *
 * <p>字段全部可空，null 表示「这次不改」，而不是「改成空」：
 * 场次没有其他需要清空的字段——title、时间、名额都不能为空。
 *
 * <p>场地要清空时传 {@code clearVenue = true}（转成线上场次）：Long 型的 venueId 用 null
 * 表达不了「清空」，只能单独要一个布尔。clearVenue 与 venueId 不能同时出现，
 * 且同样受 booked = 0 限制——场地变了，票上的入场地点就变了。
 *
 * <p>能不能改由 Service 判断：booked &gt; 0 时禁止改时间与场地，capacity 只能调大，
 * status 只接受 OPEN / CLOSED。
 */
@Data
public class SessionUpdateRequest {

    @Size(max = 128, message = "场次名称最长 128 个字符")
    private String title;

    private Long venueId;

    /** true 表示清空场地（venue_id 与 venue_name 置 NULL），此时不要传 venueId */
    private boolean clearVenue;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    @Min(value = 1, message = "场次名额至少为 1")
    private Integer capacity;

    private SessionStatus status;
}
