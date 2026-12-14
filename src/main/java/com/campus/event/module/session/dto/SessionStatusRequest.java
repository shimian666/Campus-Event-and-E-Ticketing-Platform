package com.campus.event.module.session.dto;

import com.campus.event.module.session.enums.SessionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 开放 / 关闭场次入参（文档 7.4.4 的 PATCH /api/sessions/{id}/status）。
 *
 * <p>只接受 OPEN 与 CLOSED；传 FINISHED 在 Service 里拒绝——终态只能由活动结束置位。
 * 传当前已是的状态视为幂等成功，不报错。
 */
@Data
@Schema(description = "开放或关闭场次入参")
public class SessionStatusRequest {

    @NotNull(message = "场次状态不能为空")
    @Schema(description = "目标场次状态，仅接受 OPEN 与 CLOSED；FINISHED 由系统置位，不允许手工传入", example = "CLOSED")
    private SessionStatus status;
}
