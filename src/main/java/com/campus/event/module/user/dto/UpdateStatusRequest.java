package com.campus.event.module.user.dto;

import jakarta.validation.constraints.NotNull;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 启用 / 禁用账号入参（文档 4.4.3）。status 只接受 0 与 1，其余值在 Service 里拒绝。
 */
@Schema(description = "启用 / 禁用账号入参，status 只接受 0 与 1")
@Data
public class UpdateStatusRequest {

    @NotNull(message = "状态不能为空")
    @Schema(description = "账号状态：1 正常 / 0 禁用，其余值会被拒绝", example = "1")
    private Integer status;
}
