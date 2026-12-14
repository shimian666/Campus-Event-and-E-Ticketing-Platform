package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 取消报名的结果（文档 9.4.6 的响应示例 + 3.5 幂等约定）。
 *
 * <p>changed 是幂等约定的一部分：重复点击取消返回 code=0 且 changed=false，
 * 不当作错误，前端据此提示「已取消」而不是「取消失败」。
 * releasedStock / releasedSeat 只有在真正发生回补时才为 true。
 */
@Data
@Schema(description = "取消报名结果")
public class CancelResultVO {

    @Schema(description = "报名 id", example = "1")
    private Long id;

    @Schema(description = "取消后的报名状态", example = "CANCELLED")
    private RegistrationStatus status;

    /** 本次是否真的改变了状态 */
    @Schema(description = "本次是否真的改变了状态，重复取消为 false", example = "false")
    private boolean changed;

    @Schema(description = "是否回补了场次名额", example = "true")
    private boolean releasedStock;

    @Schema(description = "是否释放了座位", example = "false")
    private boolean releasedSeat;

    public static CancelResultVO unchanged(Long id, RegistrationStatus status) {
        CancelResultVO vo = new CancelResultVO();
        vo.setId(id);
        vo.setStatus(status);
        vo.setChanged(false);
        return vo;
    }
}
