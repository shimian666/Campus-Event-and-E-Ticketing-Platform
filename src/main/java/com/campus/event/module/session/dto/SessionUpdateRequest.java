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
 * 场次没有需要清空的字段——title、时间、名额都不能为空，venueId 要清空得先确认无人报名，
 * 目前文档没有给出清空场地的语义，因此不做（如需线上化，关场后新建场次）。
 *
 * <p>能不能改由 Service 判断：booked &gt; 0 时禁止改时间与场地，capacity 只能调大，
 * status 只接受 OPEN / CLOSED。
 */
@Data
public class SessionUpdateRequest {

    @Size(max = 128, message = "场次名称最长 128 个字符")
    private String title;

    private Long venueId;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    @Min(value = 1, message = "场次名额至少为 1")
    private Integer capacity;

    private SessionStatus status;
}
