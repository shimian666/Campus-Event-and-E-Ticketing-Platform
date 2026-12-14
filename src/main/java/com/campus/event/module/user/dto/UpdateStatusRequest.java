package com.campus.event.module.user.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 启用 / 禁用账号入参（文档 4.4.3）。status 只接受 0 与 1，其余值在 Service 里拒绝。
 */
@Data
public class UpdateStatusRequest {

    @NotNull(message = "状态不能为空")
    private Integer status;
}
